// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.rifisfun.api.spoofclient

import app.edbfi.behaviour.reddit.oauth.OAuthOptions
import app.edbfi.patches.rifisfun.EXTENSION
import app.edbfi.patches.rifisfun.RIF_IS_FUN
import app.edbfi.patches.rifisfun.extensionPatch
import app.edbfi.patches.rifisfun.matchUserAgent
import app.edbfi.patches.shared.alwaysReturn
import app.edbfi.patches.shared.callee
import app.edbfi.patches.shared.fillStandIn
import app.edbfi.patches.shared.insert
import app.edbfi.patches.shared.one
import app.edbfi.patches.shared.parameterList
import app.edbfi.patches.shared.prototype
import app.edbfi.patches.shared.replace
import app.edbfi.patches.shared.replaceBody
import app.edbfi.patches.shared.rewriteStrings
import app.edbfi.patches.shared.smali
import app.edbfi.patches.shared.string
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val SPOOF = "$EXTENSION/SpoofClient;"

// The app sent old.reddit.com's compact page, which now redirects to the full one; www.reddit.com serves Reddit's
// current login on the same page.
private const val AUTHORIZE_URL = "https://www.reddit.com/api/v1/authorize"

@Suppress("unused")
val spoofClientPatch =
    patch(
        name = "Spoof client",
        description = "Restores login and browsing by using another app's Reddit OAuth client.",
        default = true,
    ) {
        compatibleWith(RIF_IS_FUN)
        dependsOn(extensionPatch)

        val clientId by stringOption(
            key = "OAuth client ID",
            default = OAuthOptions.DEFAULT_CLIENT_ID,
            description =
            "The Reddit OAuth client ID of an installed app. The default is RedReader's. " +
                "Change the redirect URI and User-Agent with it.",
            required = true,
        ) { OAuthOptions.clientIdProblem(it) == null }

        val redirectUri by stringOption(
            key = "Redirect URI",
            default = OAuthOptions.DEFAULT_REDIRECT_URI,
            description = "The redirect URI registered for the client ID, without characters that need URL encoding.",
            required = true,
        ) { OAuthOptions.redirectUriProblem(it) == null }

        val userAgent by stringOption(
            key = "User-Agent",
            default = OAuthOptions.DEFAULT_USER_AGENT,
            description = "The User-Agent of the app that owns the client ID, used for Reddit API requests.",
            required = true,
        ) { OAuthOptions.userAgentProblem(it) == null }

        execute {
            val id = clientId!!
            val redirect = redirectUri!!
            val agent = OAuthOptions.userAgent(userAgent!!)

            val authorize = AuthorizeUrlFingerprint.matchSingle().method
            val redirectMethods = RedirectUriFingerprint.matchAll().map { it.method }
            val callback = LoginCallbackFingerprint.matchSingle().method
            val tokenHeader = TokenHeaderFingerprint.matchSingle().method
            val appTokenCheck = AppTokenCheckFingerprint.matchSingle().method
            val appToken = AppTokenFingerprint.matchSingle().method
            val onCreate = ApplicationOnCreateFingerprint.matchSingle().method
            val loginSettings = LoginSettingsFingerprint.matchSingle().method
            val apiUserAgent = matchUserAgent().method

            // The authorize URL's host goes first, as the redirect URI could be the app's own authorize URL, and its client ID,
            // set after the app decodes its own, once the literals are counted.
            authorize.rewriteStrings(1, "authorize URL") { if (it == APP_AUTHORIZE_URL) AUTHORIZE_URL else null }
            // The redirect URI: in the authorize URL, where the login WebView catches the redirect, and in the code
            // exchange, which Reddit checks against the authorize request.
            val catches = redirectMethods.count { it.name == "shouldOverrideUrlLoading" }
            val exchanges = redirectMethods.count { method -> method.instructions.any { it.string == "authorization_code" } }
            val literals = redirectMethods.sumOf { method -> method.rewriteStrings { if (it == APP_REDIRECT_URI) redirect else null } }
            if (literals != 3 || catches != 1 || exchanges != 1 || redirectMethods.none { it.definingClass == authorize.definingClass && it.name == authorize.name }) {
                throw PatchException(
                    "Expected the redirect URI once each in the authorize URL, the WebView's redirect catch and the code exchange, " +
                        "found it in ${redirectMethods.map { "${it.definingClass}->${it.name}" }}",
                )
            }
            authorize.setQueryParameter("client_id", id)
            // The login WebView takes Reddit's answer at the redirect URI's address only.
            callback.checkCallback(authorize.definingClass, redirect)
            tokenHeader.setAuthorization(OAuthOptions.basicAuthorization(id))

            // Logged out, every Reddit API request takes the app-only token; see AppToken in behaviour/.
            appTokenCheck.replaceBody(
                """
                    invoke-static { p0 }, $SPOOF->usesAppToken(Landroid/net/Uri;)Z
                    move-result p0
                    return p0
                """,
            )
            // The note of which client the token was issued to is kept in the app's preferences.
            onCreate.insert(0, "invoke-static/range { p0 .. p0 }, $SPOOF->init(Landroid/app/Application;)V")
            appToken.keepAppTokenOfThisClient()
            fillStandIn("$SPOOF->clientId()Ljava/lang/String;", id)

            // Reddit blocks the login page when the WebView identifies itself as the API client.
            val setters = loginSettings.instructions.withIndex().filter { it.value.isStringCall("Landroid/webkit/WebSettings;", "setUserAgentString") }
            loginSettings.removeInstruction(setters.one("login User-Agent override").index)
            apiUserAgent.alwaysReturn(agent)
        }
    }

/**
 * Sends [value] as the query parameter [name] of the URL the method builds: the value register of its
 * `appendQueryParameter(name, value)` call gets [value] just before the call.
 */
private fun MutableMethod.setQueryParameter(
    name: String,
    value: String,
) {
    val calls =
        instructions.withIndex().filter { (index, instruction) ->
            instruction.isStringCall("Landroid/net/Uri\$Builder;", "appendQueryParameter") && index > 0 &&
                getInstruction<Instruction>(index - 1).let { it.string == name && (it as OneRegisterInstruction).registerA == (instruction as FiveRegisterInstruction).registerD }
        }
    val index = calls.one("$name parameter in ${this.name}").index
    val register = getInstruction<FiveRegisterInstruction>(index).registerE
    insert(index, "const-string v$register, \"$value\"")
}

/** Makes the method, which sets a token request's Authorization header, set [authorization]. */
private fun MutableMethod.setAuthorization(authorization: String) {
    val name = instructions.indices.filter { instructions[it].string == "Authorization" }.one("Authorization header in $name")
    val setHeader = instructions.getOrNull(name + 1)?.getReference<MethodReference>()
    if (AccessFlags.STATIC.isSet(accessFlags) || returnType != "V" || parameterTypes.size < 2 ||
        setHeader?.parameterList != "Ljava/lang/String;Ljava/lang/String;" || setHeader.definingClass != parameterTypes[1]
    ) {
        throw PatchException("${this.name} doesn't set the header on its request")
    }
    replaceBody(
        """
            const-string v0, "Authorization"
            const-string v1, "$authorization"
            invoke-virtual { p2, v0, v1 }, ${setHeader.smali()}
            return-void
        """,
        locals = 2,
    )
}

/**
 * Makes the app-only token getter get a new token when the cached one wasn't issued to this client ID, and note each
 * token it hands out; see SpoofClient.appTokenExpiry.
 */
private fun MutableMethod.keepAppTokenOfThisClient() {
    // The first long it reads is the expiry; the time comes after.
    val expiry = instructions.indexOfFirst { it.opcode == Opcode.MOVE_RESULT_WIDE }
    val readToken = expiry - 2
    if (readToken < 0 ||
        getInstruction<Instruction>(expiry - 1).let { it.opcode != Opcode.INVOKE_VIRTUAL || it.getReference<MethodReference>()?.returnType != "J" } ||
        getInstruction<Instruction>(readToken).opcode != Opcode.MOVE_RESULT_OBJECT
    ) {
        throw PatchException("$name doesn't read the token right before its expiry")
    }
    val token = getInstruction<OneRegisterInstruction>(readToken).registerA
    val expiryRegister = getInstruction<OneRegisterInstruction>(expiry).registerA
    val returns = instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_OBJECT }.map { it.index }
    val returnIndex = returns.one("return in $name")
    val returned = getInstruction<OneRegisterInstruction>(returnIndex).registerA
    // The expiry's move-result-wide writes both halves of the pair; the token must survive it to reach the hook.
    if (token == expiryRegister || token == expiryRegister + 1) throw PatchException("$name reads its expiry into the token's register")
    if (returnIndex <= expiry) throw PatchException("$name returns before it reads its expiry")
    insert(returnIndex, "invoke-static { v$returned }, $SPOOF->appTokenIssued(Ljava/lang/String;)V")
    insert(
        expiry + 1,
        """
            invoke-static { v$token, v$expiryRegister, v${expiryRegister + 1} }, $SPOOF->appTokenExpiry(Ljava/lang/String;J)J
            move-result-wide v$expiryRegister
        """,
    )
}

/** Whether this is a virtual call to [definingClass]'s [name] that takes only strings. */
private fun Instruction.isStringCall(
    definingClass: String,
    name: String,
): Boolean {
    val reference = getReference<MethodReference>() ?: return false
    return opcode == Opcode.INVOKE_VIRTUAL && reference.definingClass == definingClass && reference.name == name &&
        reference.parameterTypes.all { it == "Ljava/lang/String;" }
}

/**
 * Makes the login WebView's callback take only Reddit's answer at the [redirect] URI's address: its prefix check becomes
 * SpoofClient.matchesEndpoint, and it stays on the page when SpoofClient says a navigation can't be this login's answer.
 * [helper] is the OAuth helper class, which holds the login's state.
 */
private fun MutableMethod.checkCallback(
    helper: String,
    redirect: String,
) {
    // The redirect URI, then url.startsWith(redirect).
    val check = instructions.indices.filter { instructions[it].isStringCall("Ljava/lang/String;", "startsWith") }.one("prefix check in $name")
    val call = getInstruction<FiveRegisterInstruction>(check)
    val literal = instructions.getOrNull(check - 1)
    if (literal?.string != redirect || (literal as OneRegisterInstruction).registerA != call.registerD) {
        throw PatchException("$name doesn't check that its URL starts with the redirect URI")
    }
    val session = callee("login session", Opcode.INVOKE_STATIC) { it.definingClass == helper && it.prototype == "()$helper" }
    val stateCheck = callee("state check", Opcode.INVOKE_VIRTUAL) { it.definingClass == helper && it.prototype == "(Ljava/lang/String;)Z" }
    replace(check, "invoke-static { v${call.registerC}, v${call.registerD} }, $SPOOF->matchesEndpoint(Ljava/lang/String;Ljava/lang/String;)Z")
    fillStandIn(
        "$SPOOF->isLoginState(Ljava/lang/String;)Z",
        locals = 1,
        """
            invoke-static { }, ${session.smali()}
            move-result-object v0
            invoke-virtual { v0, p0 }, ${stateCheck.smali()}
            move-result v0
            return v0
        """,
    )
    insert(
        0,
        """
            const-string v0, "$redirect"
            invoke-static { p2, v0 }, $SPOOF->ignores(Ljava/lang/String;Ljava/lang/String;)Z
            move-result v0
            if-eqz v0, :original
            return v0
        """,
        locals = 1,
    )
}
