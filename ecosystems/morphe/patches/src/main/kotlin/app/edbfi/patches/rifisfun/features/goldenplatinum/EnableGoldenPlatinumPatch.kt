// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.features.goldenplatinum

import app.edbfi.behaviour.rifisfun.platinum.ProScreens
import app.edbfi.behaviour.rifisfun.platinum.ProTexts
import app.edbfi.behaviour.xml.dom.DomNode
import app.edbfi.patches.rifisfun.EXTENSION
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.extensionPatch
import app.edbfi.patches.shared.alwaysReturn
import app.edbfi.patches.shared.elements
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.localRegisters
import app.edbfi.patches.shared.one
import app.edbfi.patches.shared.replace
import app.edbfi.patches.shared.smali
import app.edbfi.patches.shared.string
import app.edbfi.patches.shared.withDocuments
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.getMutableMethod
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Document
import org.w3c.dom.Element

// The pro checks this version has: tablet layout, cards, the native gallery and album viewers, custom themes and
// their scripts, moderator tools, Reddit's visited-links sync, synccit and new post notifications.
private const val PRO_CHECKS = 24

private const val PARSER = "Lorg/xmlpull/v1/XmlPullParser;"

@Suppress("unused")
val enableGoldenPlatinumPatch =
    patch(
        name = "Enable golden platinum",
        description = "Enables the golden platinum features that work without rif's servers, hides those that need them, and makes the ads setting switch only ads.",
        default = true,
    ) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        execute {
            unlockFeatures()
            skipHiddenInSearch(SettingsSearchParserFingerprint.matchSingle().method)
            // The theme list stays empty, so the screen asks redditthemes.com for nothing.
            ThemeShopRequestFingerprint.matchSingle().method.alwaysReturn()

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
    val adsEnabled = settingGetter(ProScreens.ADS)
    val checks = proChecks(adsEnabled)
    val count = checks.sumOf { it.equals.size }
    if (count != PRO_CHECKS) throw PatchException("Expected $PRO_CHECKS pro checks, found $count")
    val builtWithAds = builtWithAdsChecks()
    if (builtWithAds.size != 4) throw PatchException("Expected 4 settings checks of built_with_ads, found ${builtWithAds.size}")
    val albumAdapter = AlbumAdapterFingerprint.matchSingle().method
    val albumAdsOn = AlbumAdsEnabledFingerprint.matchSingle().originalMethod
    // It has no register of its own, and first overwrites its unused Activity parameter, p1: the check can use that.
    val first = albumAdapter.instructions.first()
    if (first.opcode != Opcode.NEW_INSTANCE || (first as OneRegisterInstruction).registerA != albumAdapter.localRegisters() + 1) {
        throw PatchException("${albumAdapter.name} doesn't start by overwriting its Activity parameter")
    }
    val backend = NewPostPushInitFingerprint.matchSingle().originalMethod.definingClass

    // `"…redditdonation".equals(packageName)` becomes the literal compared to itself: true.
    for (check in checks) {
        for ((index, receiver) in check.equals) {
            check.method.replace(index, "invoke-virtual { v$receiver, v$receiver }, Ljava/lang/String;->equals(Ljava/lang/Object;)Z")
        }
    }
    // As in the paid build, the settings screens don't grey out the pro settings while ads are off.
    for ((method, index) in builtWithAds) {
        val register = method.getInstruction<OneRegisterInstruction>(index).registerA
        method.replace(index, if (register <= 15) "const/4 v$register, 0x0" else "const/16 v$register, 0x0")
    }
    // The free app opened albums only with ads on, so it always slotted ads between the images; with ads off now,
    // the slots would stay "Loading ad…".
    albumAdapter.insert(
        0,
        """
            invoke-direct { p0 }, ${albumAdsOn.smali()}
            move-result p1
            if-nez p1, :original
            return-object p2
        """,
    )
    // synccit.com no longer answers (Cloudflare 522); rifnotifier.talklittle.com has no address. The new post setting
    // goes off too, so a new push token doesn't subscribe again and the drawer shows no notify badge.
    settingGetter(ProScreens.SYNCCIT).getMutableMethod().alwaysReturn(false)
    settingGetter(ProScreens.NEW_POSTS).getMutableMethod().alwaysReturn(false)
    NewPostPushAvailableFingerprint(backend).matchSingle().method.alwaysReturn(false)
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
private fun skipHiddenInSearch(method: MutableMethod) {
    val code = method.instructions
    val endsWith = code.indices.filter {
        code[it].getReference<MethodReference>()?.smali() == "Ljava/lang/String;->endsWith(Ljava/lang/String;)Z" && code.getOrNull(it - 1)?.string == "Preference"
    }.one("check that a tag ends in Preference in ${method.name}")
    val getName = code.getOrNull(endsWith - 3) as? FiveRegisterInstruction
    val tag = code.getOrNull(endsWith - 2) as? OneRegisterInstruction
    if (getName?.getReference<MethodReference>()?.smali() != "$PARSER->getName()Ljava/lang/String;" ||
        tag?.opcode != Opcode.MOVE_RESULT_OBJECT || (code[endsWith] as? FiveRegisterInstruction)?.registerC != tag.registerA
    ) {
        throw PatchException("${method.name} doesn't read the tag from its parser")
    }
    method.replace(endsWith - 3, "invoke-static { v${getName.registerC} }, $EXTENSION/SettingsSearch;->tag($PARSER)Ljava/lang/String;")
}
