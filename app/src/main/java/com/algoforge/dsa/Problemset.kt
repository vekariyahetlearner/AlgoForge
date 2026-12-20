package com.algoforge.dsa

import org.json.JSONObject

internal fun fullProfile(profile: LeetCodeProfile, accepted: Set<String>): LeetCodeProfile {
    if (accepted.size < profile.total)
        throw ProfileError("Found ${accepted.size} solves, but the profile reports ${profile.total}. Check your active LeetCode session and retry.")
    return profile.copy(slugs = accepted + profile.slugs, fullSyncAt = System.currentTimeMillis())
}

internal class LoginRequired(message: String) : ProfileError(message)

internal fun signedInUser(response: JSONObject, expected: String?): String {
    val user = response.getJSONObject("data").getJSONObject("userStatus")
    if (!user.getBoolean("isSignedIn")) throw LoginRequired("Sign in to LeetCode to resume sync.")
    val name = user.getString("username")
    if (name.isBlank()) throw ProfileError("LeetCode did not return a username.")
    if (expected != null && !name.equals(expected, true))
        throw LoginRequired("Sign in as @$expected or disconnect to switch accounts.")
    return name
}

// The server caps a page at 100. Advance by the actual number returned.
internal class AcceptedPages(private val username: String) {
    private val slugs = linkedSetOf<String>()
    val offset get() = slugs.size
    var total = -1
        private set
    val complete get() = offset == total

    fun append(response: JSONObject) {
        if (response.optJSONArray("errors")?.length()?.let { it > 0 } == true)
            throw ProfileError("LeetCode couldn't load the problemset. Try again later.")
        val data = response.getJSONObject("data")
        signedInUser(response,username)
        val list = data.getJSONObject("questionList")
        val count = list.getInt("totalNum")
        val rows = list.getJSONArray("data")
        if ((total != -1 && count != total) || count !in 0..50000 ||
            offset + rows.length() > count || (offset < count && rows.length() == 0))
            throw ProfileError("Incomplete problemset. Retry sync to load all pages.")
        total = count
        for (i in 0 until rows.length()) {
            val item = rows.getJSONObject(i)
            val slug = item.getString("titleSlug").lowercase()
            if (!item.getString("status").equals("ac", true) || slug.isBlank() || !slugs.add(slug))
                throw ProfileError("Unexpected problemset response. Retry sync.")
        }
    }

    fun result(): Set<String> {
        check(complete)
        return slugs.toSet()
    }
}
