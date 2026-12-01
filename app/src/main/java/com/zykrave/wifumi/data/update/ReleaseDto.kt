package com.zykrave.wifumi.data.update

import com.zykrave.wifumi.domain.update.ReleaseAsset
import com.zykrave.wifumi.domain.update.ReleaseInfo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ReleaseAssetDto(
    @SerialName("name") val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("size") val size: Long = 0L,
    @SerialName("content_type") val contentType: String = ""
)

@Serializable
data class ReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("name") val name: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("draft") val draft: Boolean = false,
    @SerialName("assets") val assets: List<ReleaseAssetDto> = emptyList()
)

fun ReleaseDto.toDomain(): ReleaseInfo = ReleaseInfo(
    tagName = tagName,
    name = name.orEmpty(),
    bodyMarkdown = body.orEmpty(),
    htmlUrl = htmlUrl,
    publishedAtIso = publishedAt.orEmpty(),
    isPrerelease = prerelease,
    isDraft = draft,
    assets = assets.map {
        ReleaseAsset(
            name = it.name,
            browserDownloadUrl = it.browserDownloadUrl,
            sizeBytes = it.size,
            contentType = it.contentType
        )
    }
)
