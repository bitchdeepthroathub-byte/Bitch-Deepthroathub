package com.bitch_deepthroathub

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element
import java.net.URI

class BitchDeepthroatHubProvider : MainAPI() {
    override var mainUrl = "https://topvid.tv"
    override var name = "Bitch-Deepthroathub"
    override val hasMainPage = true
    override var lang = "en"
    override val supportedTypes = setOf(TvType.NSFW)

    private val minDurationSeconds = 1200 // 20 minutes
    private val minQualityHeight = 720
    private val allowUnknownQuality = true

    private data class SiteSource(
        val id: String,
        val label: String,
        val baseUrl: String,
        val homePath: String,
        val searchTemplate: String,
        val cardSelector: String
    )

    private val sources = listOf(
        SiteSource(
            id = "topvid",
            label = "Topvid (20m+)",
            baseUrl = "https://topvid.tv",
            homePath = "/",
            searchTemplate = "https://topvid.tv/?s=%s",
            cardSelector = "article, .video-item, .thumb, .item, .video"
        ),
        SiteSource(
            id = "pxppink",
            label = "PxpPink (20m+)",
            baseUrl = "https://pxp.pink",
            homePath = "/",
            searchTemplate = "https://pxp.pink/?s=%s",
            cardSelector = "article, .video-item, .thumb, .item, .video"
        ),
        SiteSource(
            id = "helloporn",
            label = "HelloPorn (20m+)",
            baseUrl = "https://helloporn.com",
            homePath = "/",
            searchTemplate = "https://helloporn.com/?s=%s",
            cardSelector = "article, .video-item, .thumb, .item, .video"
        ),
        SiteSource(
            id = "dinotube",
            label = "DinoTube (20m+)",
            baseUrl = "https://www.dinotube.com",
            homePath = "/",
            searchTemplate = "https://www.dinotube.com/?s=%s",
            cardSelector = "article, .video-item, .thumb, .item, .video"
        ),
        SiteSource(
            id = "eporner",
            label = "Eporner Tag (20m+)",
            baseUrl = "https://www.eporner.com",
            homePath = "/tag/free-porn-0MmzhEJW/",
            searchTemplate = "https://www.eporner.com/search/%s/",
            cardSelector = "article, .video-item, .thumb, .item, .mb"
        ),
        SiteSource(
            id = "bigfuck",
            label = "BigFuck Deepthroat (20m+)",
            baseUrl = "https://bigfuck.tv",
            homePath = "/category/deepthroat/30min/",
            searchTemplate = "https://bigfuck.tv/?s=%s",
            cardSelector = "article, .video-item, .thumb, .item, .box"
        )
    )

    private fun resolveUrl(baseUrl: String, rawUrl: String?): String? {
        val cleaned = rawUrl?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("javascript:", true) && !it.startsWith("data:", true) }
            ?: return null
        return runCatching {
            URI(baseUrl.trimEnd('/') + "/").resolve(cleaned).toString()
        }.getOrNull()
    }

    private fun parseDurationSeconds(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val match = Regex("""\b(\d{1,2}:)?\d{1,2}:\d{2}\b""").find(text)?.value ?: return null
        val parts = match.split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    private fun detectQualityHeight(url: String, contextText: String): Int? {
        val combined = "$url $contextText".lowercase()
        if (Regex("""\b(2160p|4k|uhd)\b""").containsMatchIn(combined)) return 2160
        if (Regex("""\b(1440p|2k|qhd)\b""").containsMatchIn(combined)) return 1440
        if (Regex("""\b(1080p|fhd)\b""").containsMatchIn(combined)) return 1080
        if (Regex("""\b(720p|hd)\b""").containsMatchIn(combined)) return 720
        if (Regex("""\b480p\b""").containsMatchIn(combined)) return 480
        if (Regex("""\b360p\b""").containsMatchIn(combined)) return 360
        if (Regex("""\b240p\b""").containsMatchIn(combined)) return 240

        val resMatch = Regex("""(?:_|/|-|x)(\d{3,4})p\b""").find(url.lowercase())
            ?: Regex("""\b\d{3,4}x(\d{3,4})\b""").find(combined)
        return resMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun mapQualityConstant(height: Int?): Int {
        return when {
            height == null -> Qualities.Unknown.value
            height >= 2160 -> Qualities.P2160.value
            height >= 1440 -> Qualities.P1440.value
            height >= 1080 -> Qualities.P1080.value
            height >= 720 -> Qualities.P720.value
            height >= 480 -> Qualities.P480.value
            height >= 360 -> Qualities.P360.value
            else -> Qualities.P240.value
        }
    }

    private fun buildPageUrl(source: SiteSource, page: Int): String {
        val cleanBase = source.baseUrl.trimEnd('/')
        val cleanPath = source.homePath.trim('/')
        val basePage = if (cleanPath.isEmpty()) "$cleanBase/" else "$cleanBase/$cleanPath/"
        return if (page <= 1) basePage else "${basePage.trimEnd('/')}/page/$page/"
    }

    private fun Element.toSearchResponse(source: SiteSource): SearchResponse? {
        val anchor = this.selectFirst("a[href]") ?: return null
        val href = resolveUrl(source.baseUrl, anchor.attr("href")) ?: return null
        val rawTitle = anchor.attr("title").ifBlank {
            this.selectFirst("h2, h3, h4, .title, .video-title, .name")?.text()
                ?: this.selectFirst("img")?.attr("alt")
                ?: anchor.text()
        }.trim()
        if (rawTitle.isBlank()) return null

        val durationText = this.selectFirst(
            ".duration, .time, .video-duration, span[class*=duration], span[class*=time]"
        )?.text()
        val seconds = parseDurationSeconds(durationText)
        if (seconds != null && seconds < minDurationSeconds) return null

        val img = this.selectFirst("img")
        val posterUrl = resolveUrl(
            source.baseUrl,
            img?.attr("data-src")?.ifBlank { null }
                ?: img?.attr("data-original")?.ifBlank { null }
                ?: img?.attr("src")
        )

        return newMovieSearchResponse("${source.id.uppercase()}: $rawTitle", href, TvType.NSFW) {
            this.posterUrl = posterUrl
        }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val lists = mutableListOf<HomePageList>()

        for (source in sources) {
            val url = buildPageUrl(source, page)
            val doc = runCatching {
                app.get(url, referer = "${source.baseUrl}/", timeout = 15).document
            }.getOrNull() ?: continue

            val items = doc.select(source.cardSelector)
                .mapNotNull { it.toSearchResponse(source) }
                .distinctBy { it.url }

            if (items.isNotEmpty()) {
                lists.add(HomePageList(source.label, items, isHorizontalImages = true))
            }
        }

        return newHomePageResponse(list = lists, hasNext = lists.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val results = mutableListOf<SearchResponse>()
        for (source in sources) {
            val encodedQuery = if (source.id == "eporner") {
                query.trim().replace(Regex("""\s+"""), "-")
            } else {
                query.trim().replace(Regex("""\s+"""), "+")
            }
            val searchUrl = String.format(source.searchTemplate, encodedQuery)
            val doc = runCatching {
                app.get(searchUrl, referer = "${source.baseUrl}/", timeout = 15).document
            }.getOrNull() ?: continue

            val items = doc.select(source.cardSelector)
                .mapNotNull { it.toSearchResponse(source) }
            results.addAll(items)
        }
        return results.distinctBy { it.url }
    }

    private fun detectSourceForUrl(url: String): SiteSource {
        return sources.firstOrNull {
            url.contains(it.baseUrl.removePrefix("https://").removePrefix("http://"), ignoreCase = true)
        } ?: sources.first()
    }

    override suspend fun load(url: String): LoadResponse {
        val source = detectSourceForUrl(url)
        val doc = app.get(url, referer = "${source.baseUrl}/", timeout = 15).document
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: "${source.id.uppercase()} Video"
        val poster = resolveUrl(
            source.baseUrl,
            doc.selectFirst("meta[property=og:image]")?.attr("content")
                ?: doc.selectFirst("video")?.attr("poster")
        )

        return newMovieLoadResponse(title, url, TvType.NSFW, url) {
            this.posterUrl = poster
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val source = detectSourceForUrl(data)
        val refererUrl = "${source.baseUrl}/"
        val response = app.get(data, referer = refererUrl, timeout = 15)
        val pageHtml = response.text
        val doc = response.document
        var found = false

        val candidateStreams = mutableListOf<Pair<String, ExtractorLinkType>>()

        doc.select("video source[src], video[src]")
            .mapNotNull { resolveUrl(source.baseUrl, it.attr("src")) }
            .forEach { src ->
                val type = if (src.contains(".m3u8", ignoreCase = true)) {
                    ExtractorLinkType.M3U8
                } else {
                    ExtractorLinkType.VIDEO
                }
                candidateStreams.add(src to type)
            }

        Regex("""https?://[^\s"'<>\\]+\.m3u8[^\s"'<>\\]*""")
            .findAll(pageHtml)
            .map { it.value.replace("\\/", "/") }
            .forEach { candidateStreams.add(it to ExtractorLinkType.M3U8) }

        Regex("""https?://[^\s"'<>\\]+\.mp4[^\s"'<>\\]*""")
            .findAll(pageHtml)
            .map { it.value.replace("\\/", "/") }
            .forEach { candidateStreams.add(it to ExtractorLinkType.VIDEO) }

        for ((streamUrl, linkType) in candidateStreams.distinctBy { it.first }) {
            val height = detectQualityHeight(streamUrl, pageHtml)
            if (height != null && height < minQualityHeight) {
                continue
            }
            if (height == null && !allowUnknownQuality) {
                continue
            }

            val qualityLabel = height?.let { "${it}p" } ?: "Auto"
            val formatLabel = if (linkType == ExtractorLinkType.M3U8) "HLS" else "MP4"

            callback.invoke(
                newExtractorLink(
                    source = this.name,
                    name = "${source.id.uppercase()} $qualityLabel ($formatLabel)",
                    url = streamUrl,
                    type = linkType
                ) {
                    this.referer = refererUrl
                    this.quality = mapQualityConstant(height)
                }
            )
            found = true
        }

        if (!found) {
            val embedUrls = doc.select("iframe[src]")
                .mapNotNull { resolveUrl(source.baseUrl, it.attr("src")) }
                .distinct()

            for (embedUrl in embedUrls) {
                val loaded = runCatching {
                    loadExtractor(embedUrl, refererUrl, subtitleCallback) { link ->
                        callback.invoke(link)
                        found = true
                    }
                }.getOrDefault(false)
                if (loaded) found = true
            }
        }

        return found
    }
}
