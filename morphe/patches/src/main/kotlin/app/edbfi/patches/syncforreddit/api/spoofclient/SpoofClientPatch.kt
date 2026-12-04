// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.syncforreddit.api.spoofclient

import app.edbfi.behaviour.reddit.oauth.OAuthOptions
import app.edbfi.patches.shared.returnEarlyEdit
import app.edbfi.patches.shared.rewriteStrings
import app.edbfi.patches.syncforreddit.SYNC_FOR_REDDIT
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.util.matchSingle

private const val WWW_HOST = "https://www.reddit.com/"

@Suppress("unused")
val spoofClientPatch =
    patch(
        name = "Spoof client",
        description = "Restores login and browsing by using another app's Reddit OAuth client.",
        default = true,
    ) {
        compatibleWith(SYNC_FOR_REDDIT)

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
            description = "The User-Agent sent to Reddit: that of the app the client ID belongs to.",
            required = true,
        ) { OAuthOptions.userAgentProblem(it) == null }

        execute {
            val id = clientId!!
            val basic = OAuthOptions.basicAuthorization(id)

            val edits =
                listOf(
                    RedirectUriFingerprint.matchSingle().method.returnEarlyEdit(redirectUri!!),
                    BasicAuthFingerprint.matchSingle().method.returnEarlyEdit(basic),
                    UserAgentFingerprint.matchSingle().method.returnEarlyEdit(OAuthOptions.userAgent(userAgent!!)),
                )

            // The client ID is a literal in the authorize URL; the redirect URI is appended from the method above.
            val withClientId = AuthorizeUrlFingerprint.matchSingle().method.rewriteStrings { it.withClientId(id) }.expect(1, "authorize URL")

            // ssl.reddit.com answers 301 to www.reddit.com, which turns the token POSTs into GETs.
            val toWww = SslUrlFingerprint.matchAllOrNull().orEmpty().map { match -> match.method.rewriteStrings { it.onWwwHost() } }
            if (toWww.sumOf { it.count } == 0) throw PatchException("Found no ssl.reddit.com URLs to rewrite")

            // The authorize URL is an ssl.reddit.com URL too: its host is rewritten after its client ID. The returns go in
            // last, as they move the instructions the rewrites point at.
            (listOf(withClientId) + toWww + edits).forEach { it.apply() }
        }
    }

private fun String.withClientId(id: String) = if (startsWith(AUTHORIZE_PREFIX)) replace(Regex("client_id=[^&]*"), "client_id=$id") else null

private fun String.onWwwHost() = if (startsWith(SSL_HOST)) WWW_HOST + removePrefix(SSL_HOST) else null
