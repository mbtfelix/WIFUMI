package com.zykrave.wifumi.domain.update

/**
 * Semantic Version parser and comparator (MAJOR.MINOR.PATCH[-prerelease][+build]).
 *
 * Rules:
 * - Strips a single leading "v" or "V" prefix.
 * - Compares MAJOR, MINOR, PATCH numerically (never lexicographically).
 * - A version with a pre-release suffix (e.g. 1.3.0-beta.1) is older than the
 *   corresponding release without a suffix (1.3.0).
 * - Pre-release identifiers are compared dot-by-dot per SemVer 2.0.0.
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null
) : Comparable<SemanticVersion> {

    val isPreRelease: Boolean
        get() = !preRelease.isNullOrBlank()

    fun normalized(): String = if (isPreRelease) {
        "$major.$minor.$patch-$preRelease"
    } else {
        "$major.$minor.$patch"
    }

    override fun compareTo(other: SemanticVersion): Int {
        val majorCmp = major.compareTo(other.major)
        if (majorCmp != 0) return majorCmp

        val minorCmp = minor.compareTo(other.minor)
        if (minorCmp != 0) return minorCmp

        val patchCmp = patch.compareTo(other.patch)
        if (patchCmp != 0) return patchCmp

        val thisPre = preRelease?.takeIf { it.isNotBlank() }
        val otherPre = other.preRelease?.takeIf { it.isNotBlank() }

        return when {
            thisPre == null && otherPre == null -> 0
            thisPre == null && otherPre != null -> 1   // Stable > Pre-release
            thisPre != null && otherPre == null -> -1  // Pre-release < Stable
            else -> comparePreRelease(thisPre!!, otherPre!!)
        }
    }

    override fun toString(): String = normalized()

    companion object {
        private val PART_REGEX = Regex("^[0-9]+$")
        private val PRERELEASE_ID_REGEX = Regex("^[0-9A-Za-z-]+$")

        fun parse(raw: String?): SemanticVersion? {
            if (raw.isNullOrBlank()) return null
            var cleaned = raw.trim()
            if (cleaned.startsWith('v') || cleaned.startsWith('V')) {
                cleaned = cleaned.substring(1)
            }
            if (cleaned.isEmpty()) return null

            // Strip optional build metadata (+...)
            val withoutBuild = cleaned.substringBefore('+')
            if (withoutBuild.isEmpty()) return null

            val dashIndex = withoutBuild.indexOf('-')
            val corePart: String
            val prePart: String?
            if (dashIndex >= 0) {
                corePart = withoutBuild.substring(0, dashIndex)
                prePart = withoutBuild.substring(dashIndex + 1)
                if (prePart.isEmpty()) return null
                val preIds = prePart.split('.')
                if (preIds.any { it.isEmpty() || !PRERELEASE_ID_REGEX.matches(it) }) {
                    return null
                }
            } else {
                corePart = withoutBuild
                prePart = null
            }

            val segments = corePart.split('.')
            if (segments.size != 3) return null
            if (segments.any { !PART_REGEX.matches(it) }) return null

            val major = segments[0].toIntOrNull() ?: return null
            val minor = segments[1].toIntOrNull() ?: return null
            val patch = segments[2].toIntOrNull() ?: return null

            return SemanticVersion(
                major = major,
                minor = minor,
                patch = patch,
                preRelease = prePart
            )
        }

        private fun comparePreRelease(a: String, b: String): Int {
            val aParts = a.split('.')
            val bParts = b.split('.')
            val maxLen = maxOf(aParts.size, bParts.size)
            for (i in 0 until maxLen) {
                val left = aParts.getOrNull(i)
                val right = bParts.getOrNull(i)
                if (left == null) return -1
                if (right == null) return 1

                val leftNum = left.toLongOrNull()
                val rightNum = right.toLongOrNull()
                val cmp = when {
                    leftNum != null && rightNum != null -> leftNum.compareTo(rightNum)
                    leftNum != null && rightNum == null -> -1 // Numeric < Alphanumeric per SemVer
                    leftNum == null && rightNum != null -> 1
                    else -> left.compareTo(right, ignoreCase = true)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }
    }
}
