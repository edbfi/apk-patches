// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.patches.rifisfun.features.goldenplatinum

import app.edbfi.behaviour.rifisfun.app.RifMembers
import app.edbfi.behaviour.rifisfun.platinum.ProScreens
import app.edbfi.behaviour.rifisfun.platinum.ProTexts
import app.edbfi.extension.rifisfun.bindings.SettingsSearch
import app.edbfi.patches.rifisfun.RifPatchStrings
import app.edbfi.patches.rifisfun.rifIsFun
import app.edbfi.patches.shared.node
import app.edbfi.patches.shared.rootNode
import app.edbfi.patches.shared.target
import app.reseam.patch.PatchRuntime
import app.reseam.patch.Type
import app.reseam.patch.XmlDocument
import app.reseam.patch.XmlElement
import app.reseam.patch.after
import app.reseam.patch.alwaysReturn
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.opcode
import app.reseam.patch.patch
import app.reseam.patch.points
import app.reseam.patch.redirectTo

/**
 * The paid build is a package of its own; the free one has the same features while its "Ads & pro features" setting is
 * on. Each pro check asks both: here the package comparison passes, so the setting only switches ads, as the paid
 * build has none. The package name itself stays, as the account type, providers and push messages are keyed on it.
 * Synccit and new post notifications need servers that are gone: they stay off, and their settings are hidden.
 */
val goldenPlatinum = patch(RifPatchStrings.goldenplatinum) {
    description(RifPatchStrings.goldenplatinumDescription)
    compatibleWith(rifIsFun)

    execute {
        // `"…redditdonation".equals(packageName)`, whose result is what the check reads.
        val paid = RifMembers.PRO_METHODS.map { method ->
            method.target().points("Compare the package name to the paid build's") {
                invokeVirtual { owner("java.lang.String"); name("equals"); params("java.lang.Object"); returns(Type.Boolean) }
                argument(0) { string(RifMembers.PAID_PACKAGE) }
                then { opcode(Opcode.MOVE_RESULT) }
            }.single().captureAs("paid", Type.Boolean)
        }
        val builtWithAds = RifMembers.GREYS_OUT_PRO.map { method ->
            method.target().points("Read built_with_ads") {
                invokeVirtual { owner("android.content.res.Resources"); name("getBoolean") }
                then { opcode(Opcode.MOVE_RESULT) }
            }.single().captureAs("builtWithAds", Type.Boolean)
        }
        // `parser.getName().endsWith("Preference")`: the extension reads Search the tag of those alone that show.
        val isPreference = RifMembers.SEARCH_SCREEN.target().points("Check that the element is a preference") {
            invokeVirtual { owner("java.lang.String"); name("endsWith") }
            argument(1) { string("Preference") }
        }.single()
        val tag = isPreference.previous { invokeInterface { owner("org.xmlpull.v1.XmlPullParser"); name("getName") } }
        // getName, its result, the literal, endsWith.
        check(tag.index == isPreference.index - 3) { "Settings Search no longer checks the tag it reads" }

        paid.forEach { it.after { capture("paid").assign(bool(true)) } }
        // As in the paid build, the settings screens don't grey out the pro settings while ads are off.
        builtWithAds.forEach { it.after { capture("builtWithAds").assign(bool(false)) } }
        // The free app opened albums only with ads on, so it always slotted ads between the images; with ads off now,
        // the slots would stay "Loading ad…".
        RifMembers.ALBUM_ADAPTER.target().before { whenFalse(thisObject.call(RifMembers.SHOWS_ALBUM_ADS.target())) { returnValue(param(1)) } }
        // synccit.com no longer answers (Cloudflare 522); rifnotifier.talklittle.com has no address. The new post
        // setting goes off too, so a new push token doesn't subscribe again and the drawer shows no notify badge.
        for (check in listOf(RifMembers.SYNCCIT_ENABLED, RifMembers.NEW_POSTS_ENABLED, RifMembers.NEW_POST_PUSH_AVAILABLE)) check.target().alwaysReturn(false)
        // The theme list stays empty, so the screen asks redditthemes.com for nothing.
        RifMembers.ASK_THEME_SHOP.target().alwaysReturn()
        // Settings Search leaves out what the settings screens hide, as it leaves out an element that isn't a preference.
        tag.redirectTo(SettingsSearch.tag)
        editSettings()
    }
}

/** Hides and rewords rif's settings and the theme screen's shop. */
private fun PatchRuntime.editSettings() {
    val requiresAds = resources.names("string").mapNotNull { name ->
        resources.getString(name)?.let(ProTexts::withoutRequiresAds)?.let { name to it }
    }
    check(requiresAds.size == ProTexts.REQUIRE_ADS) { "Expected ${ProTexts.REQUIRE_ADS} settings that say they need ads on, found ${requiresAds.size}" }
    (requiresAds + listOf("pref_ads_enabled" to ProTexts.ADS_TITLE, "pref_ads_enabled_summary" to ProTexts.ADS_SUMMARY)).forEach { (name, text) ->
        check(resources.setString(name, text)) { "No string $name" }
    }
    ProScreens.SCREENS.forEach { name ->
        resources.xml("xml", name).use { screen ->
            screen.declareNamespace("app", ProScreens.APP_NAMESPACE)
            ProScreens.edit(name, screen.rootNode()).run()
        }
        moveNamespacesAfterPools(name)
    }
    resources.xml("layout", "theme_activity").use { themes ->
        resources.xml("menu", "themeshop").use { menu ->
            ProScreens.hideShop(ProScreens.SHOP_VIEWS.map { themes.withId(viewId(it)).node() }, menu.withId(viewId(ProScreens.SHOP_REFRESH)).node()).run()
        }
    }
}

private fun PatchRuntime.viewId(name: String) = checkNotNull(resources.id("id", name)) { "No id $name" }

private fun XmlDocument.withId(id: UInt): XmlElement {
    val reference = "@0x" + id.toString(16).padStart(8, '0')
    return findByAttribute("android:id", reference).singleOrNull() ?: error("Expected one element with id $reference")
}
