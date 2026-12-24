// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.features.goldenplatinum

import app.edbfi.behaviour.rifisfun.app.RifMembers
import app.edbfi.behaviour.rifisfun.platinum.ProScreens
import app.edbfi.behaviour.rifisfun.platinum.ProTexts
import app.edbfi.behaviour.xml.dom.DomNode
import app.edbfi.patches.rifisfun.Catalog
import app.edbfi.patches.rifisfun.EXTENSION
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.extensionPatch
import app.edbfi.patches.shared.alwaysReturn
import app.edbfi.patches.shared.catalogPatch
import app.edbfi.patches.shared.each
import app.edbfi.patches.shared.elements
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.localRegisters
import app.edbfi.patches.shared.mutable
import app.edbfi.patches.shared.one
import app.edbfi.patches.shared.only
import app.edbfi.patches.shared.registers
import app.edbfi.patches.shared.replace
import app.edbfi.patches.shared.smali
import app.edbfi.patches.shared.withDocuments
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.document
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode
import org.w3c.dom.Document
import org.w3c.dom.Element

private const val PARSER = "Lorg/xmlpull/v1/XmlPullParser;"

@Suppress("unused")
val enableGoldenPlatinumPatch =
    catalogPatch(Catalog.GOLDENPLATINUM) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        execute {
            unlockFeatures()
            skipHiddenInSearch()
            // The theme list stays empty, so the screen asks redditthemes.com for nothing.
            RifMembers.ASK_THEME_SHOP.mutable().alwaysReturn()

            document("res/values/strings.xml").use { strings ->
                val requiresAds = strings.elements("string").mapNotNull { text -> ProTexts.withoutRequiresAds(text.textContent)?.let { text to it } }
                if (requiresAds.size != ProTexts.REQUIRE_ADS) throw PatchException("Expected ${ProTexts.REQUIRE_ADS} settings that say they need ads on, found ${requiresAds.size}")
                requiresAds.forEach { (text, rest) -> text.textContent = rest }
                strings.named("string", "pref_ads_enabled").textContent = ProTexts.ADS_TITLE
                strings.named("string", "pref_ads_enabled_summary").textContent = ProTexts.ADS_SUMMARY
            }
            for (name in ProScreens.SCREENS) {
                document("res/xml/$name.xml").use { screen ->
                    screen.declareAppNamespace()
                    ProScreens.edit(name, DomNode(screen.documentElement)).run()
                }
            }
            withDocuments(listOf("res/layout/theme_activity.xml", "res/menu/themeshop.xml")) { (themes, menu) ->
                ProScreens.hideShop(ProScreens.SHOP_VIEWS.map { DomNode(themes.withId(it)) }, DomNode(menu.withId(ProScreens.SHOP_REFRESH))).run()
            }
        }
    }

/**
 * The paid build is a package of its own; the free one has the same features while its "Ads & pro features" setting is
 * on. Each pro check asks both: here the package comparison passes, so the setting only switches ads, as the paid
 * build has none. The package name itself stays, as the account type, providers and push messages are keyed on it.
 * Synccit and new post notifications need servers that are gone: they stay off.
 */
private fun unlockFeatures() {
    // `"…redditdonation".equals(packageName)` becomes the literal compared to itself: true.
    val equals = methodCall("Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
    for (member in RifMembers.PRO_METHODS) {
        val method = member.mutable()
        val literal = method.only("comparison to the paid package", string(RifMembers.PAID_PACKAGE))
        val receiver = method.registers(literal).first()
        // R8 loads the literal right before the comparison, or before the getPackageName() call and its result.
        val comparison = method.each(equals).firstOrNull { it in literal + 1..literal + 3 && method.registers(it).first() == receiver }
            ?: throw PatchException("$member doesn't compare the package name to the paid build's")
        method.replace(comparison, "invoke-virtual { v$receiver, v$receiver }, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
    }
    // As in the paid build, the settings screens don't grey out the pro settings while ads are off.
    for (member in RifMembers.GREYS_OUT_PRO) {
        val method = member.mutable()
        val result = method.only(
            "read of built_with_ads",
            methodCall(definingClass = "Landroid/content/res/Resources;", name = "getBoolean"),
            opcode(Opcode.MOVE_RESULT),
        ) + 1
        val register = method.registers(result).first()
        method.replace(result, if (register <= 15) "const/4 v$register, 0x0" else "const/16 v$register, 0x0")
    }
    // The free app opened albums only with ads on, so it always slotted ads between the images; with ads off now,
    // the slots would stay "Loading ad…". The method has no register of its own, and first overwrites its unused Activity
    // parameter, p1: the check can use that.
    val adapter = RifMembers.ALBUM_ADAPTER.mutable()
    if (0 !in adapter.each(opcode(Opcode.NEW_INSTANCE)) || adapter.registers(0).first() != adapter.localRegisters() + 1) {
        throw PatchException("${RifMembers.ALBUM_ADAPTER} doesn't start by overwriting its Activity parameter")
    }
    adapter.insert(
        0,
        """
            invoke-direct { p0 }, ${RifMembers.SHOWS_ALBUM_ADS.smali()}
            move-result p1
            if-nez p1, :original
            return-object p2
        """,
    )
    // synccit.com no longer answers (Cloudflare 522); rifnotifier.talklittle.com has no address. The new post setting
    // goes off too, so a new push token doesn't subscribe again and the drawer shows no notify badge.
    for (check in listOf(RifMembers.SYNCCIT_ENABLED, RifMembers.NEW_POSTS_ENABLED, RifMembers.NEW_POST_PUSH_AVAILABLE)) check.mutable().alwaysReturn(false)
}

private fun Document.named(
    tag: String,
    name: String,
): Element {
    val found = elements(tag).filter { it.getAttribute("name") == name }
    return found.one("$tag $name")
}

private fun Document.withId(id: String): Element {
    val found = elements("*").filter { it.getAttribute("android:id").substringAfter('/') == id }
    return found.one("element with id $id")
}

private fun Document.declareAppNamespace() {
    val namespace = documentElement.getAttribute("xmlns:app")
    if (namespace.isNotEmpty() && namespace != ProScreens.APP_NAMESPACE) throw PatchException("The prefix app names $namespace in a preference screen")
    documentElement.setAttribute("xmlns:app", ProScreens.APP_NAMESPACE)
}

/**
 * Makes Settings Search leave out what the settings screens hide: it lists elements whose tag ends in "Preference", and
 * the extension reads it the tag, `parser.getName()`, of those alone that show.
 */
private fun skipHiddenInSearch() {
    val method = RifMembers.SEARCH_SCREEN.mutable()
    val getName = method.only(
        "check that a tag ends in Preference",
        methodCall("$PARSER->getName()Ljava/lang/String;"),
        opcode(Opcode.MOVE_RESULT_OBJECT),
        string("Preference"),
        methodCall("Ljava/lang/String;->endsWith(Ljava/lang/String;)Z"),
    )
    method.replace(getName, "invoke-static { v${method.registers(getName).first()} }, $EXTENSION/SettingsSearch;->tag($PARSER)Ljava/lang/String;")
}
