package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SearchProvider
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/** Web search, fixed sites, maps and location. */
object WebLocationCatalog {

    fun commands(): List<CommandSpec> = buildList {
        add(
            spec("web.search", CommandCategory.WEB, ActionKind.WEB_SEARCH, "جستجوی وب", "Search the web") {
                fa("جستجو|سرچ|پیدا کن|search ; گوگل|وب|اینترنت|web|google")
                en("search|google|look up ; web|internet|google")
                example(loc("توی گوگل هوا رو جستجو کن", "Google the weather"))
                requireParam(ParamType.QUERY)
                searchProvider = SearchProvider.WEB
            },
        )
        add(
            spec("web.search.images", CommandCategory.WEB, ActionKind.WEB_SEARCH, "جستجوی تصویر", "Search images") {
                fa("عکس|تصویر|image ; جستجو|سرچ|search")
                en("images|pictures ; search|google")
                example(loc("عکس گربه رو جستجو کن", "Search images of cats"))
                requireParam(ParamType.QUERY)
                searchProvider = SearchProvider.IMAGES
            },
        )
        add(
            spec("web.search.videos", CommandCategory.WEB, ActionKind.WEB_SEARCH, "جستجوی ویدیو", "Search videos") {
                fa("ویدیو|فیلم|video ; جستجو|سرچ|search")
                en("videos ; search|google")
                example(loc("ویدیو آموزش پایتون رو جستجو کن", "Search videos of Python tutorials"))
                requireParam(ParamType.QUERY)
                searchProvider = SearchProvider.VIDEOS
            },
        )
        add(
            spec("web.search.news", CommandCategory.WEB, ActionKind.WEB_SEARCH, "جستجوی خبر", "Search news") {
                fa("خبر|اخبار|news ; جستجو|سرچ|search|بخون")
                en("news ; search|google|read")
                example(loc("اخبار فناوری رو جستجو کن", "Search news about technology"))
                requireParam(ParamType.QUERY)
                searchProvider = SearchProvider.NEWS
            },
        )
        add(
            spec("web.search.shopping", CommandCategory.WEB, ActionKind.WEB_SEARCH, "جستجوی خرید", "Search shopping") {
                fa("خرید|قیمت ; جستجو|پیدا کن|search|shop")
                en("shopping|buy|price ; search|find")
                example(loc("قیمت هدفون رو جستجو کن", "Search prices for headphones"))
                requireParam(ParamType.QUERY)
                searchProvider = SearchProvider.SHOPPING
            },
        )
        add(
            spec("web.search.play", CommandCategory.WEB, ActionKind.WEB_SEARCH, "جستجو در پلی استور", "Search the Play Store") {
                fa("پلی استور|استور|play store ; جستجو|پیدا کن|search")
                en("play store|store ; search|find")
                example(loc("توی پلی استور یه بازی جستجو کن", "Search the Play Store for a game"))
                requireParam(ParamType.QUERY)
                searchProvider = SearchProvider.PLAY_STORE
            },
        )
        add(
            spec("web.search.wikipedia", CommandCategory.WEB, ActionKind.WEB_SEARCH, "جستجو در ویکی‌پدیا", "Search Wikipedia") {
                fa("ویکی‌پدیا|ویکی پدیا|wikipedia ; جستجو|پیدا کن|search")
                en("wikipedia|wiki ; search|find")
                example(loc("ویکی‌پدیا رو درباره ایران جستجو کن", "Search Wikipedia for Iran"))
                requireParam(ParamType.QUERY)
                searchProvider = SearchProvider.WIKIPEDIA
            },
        )
        add(
            spec("web.translate", CommandCategory.WEB, ActionKind.OPEN_URL, "ترجمه", "Translate") {
                fa("ترجمه|ترجمه کن|translate ; کن|به انگلیسی|به فارسی")
                en("translate ; to english|to persian|this")
                example(loc("این جمله رو ترجمه کن", "Translate this sentence"))
                requireParam(ParamType.QUERY)
                intentUri = "https://translate.google.com/?text={query}"
            },
        )
        add(
            spec("web.open.url", CommandCategory.WEB, ActionKind.OPEN_URL, "باز کردن سایت", "Open a website") {
                fa("آدرس|لینک|website|url ; باز کن|open|برو")
                en("website|url|link ; open|go to|visit")
                example(loc("آدرس example.com رو باز کن", "Open the website example.com"))
                requireParam(ParamType.URL)
            },
        )
        listOf(
            Triple("youtube", "یوتیوب|youtube", "https://www.youtube.com"),
            Triple("gmail", "جیمیل|gmail", "https://mail.google.com"),
            Triple("maps", "نقشه|maps|گوگل مپ", "https://maps.google.com"),
            Triple("drive", "درایو|drive", "https://drive.google.com"),
            Triple("github", "گیت هاب|github", "https://github.com"),
            Triple("digikala", "دیجی‌کالا|digikala", "https://www.digikala.com"),
            Triple("aparat", "آپارات|aparat", "https://www.aparat.com"),
            Triple("telegramweb", "تلگرام وب|telegram web", "https://web.telegram.org"),
        ).forEach { (id, fa, url) ->
            add(
                spec("web.site.$id", CommandCategory.WEB, ActionKind.OPEN_URL, "باز کردن $id", "Open $fa") {
                    fa("$fa ; وب|سایت|سایتش|website|web|باز کن در مرورگر")
                    en("$fa ; website|site|web")
                    example(loc("سایت ${fa.split('|').first()} رو باز کن", "Open the $id website"))
                    intentUri = url
                },
            )
        }
        add(
            spec("location.whereami", CommandCategory.LOCATION, ActionKind.WHERE_AM_I, "موقعیت من", "Where am I") {
                fa("من کجام|کجایم|موقعیت من|where am i|مکان من")
                en("where am i|my location|current location")
                example(loc("من کجام؟", "Where am I?"))
                needs(Capability.LOCATION)
            },
        )
        add(
            spec("maps.open", CommandCategory.LOCATION, ActionKind.OPEN_MAPS, "باز کردن نقشه", "Open maps") {
                fa("نقشه|گوگل مپ|maps ; باز کن|open|show")
                en("maps|google maps|map ; open|show")
                // "سایت نقشه" is the web page, not the Maps app.
                forbidFa("سایت", "وبسایت", "وب")
                forbidEn("website", "site")
                example(loc("نقشه رو باز کن", "Open maps"))
            },
        )
        add(
            spec("maps.navigate", CommandCategory.LOCATION, ActionKind.NAVIGATE, "مسیریابی", "Navigate") {
                fa("مسیریابی|مسیر|نavigate|navigate|برو به|راهنمایی کن ; به|to")
                en("navigate|directions|route ; to")
                example(loc("مسیریابی کن به فرودگاه", "Navigate to the airport"))
                requireParam(ParamType.QUERY)
            },
        )
        add(
            spec("maps.directions.walking", CommandCategory.LOCATION, ActionKind.NAVIGATE, "مسیر پیاده", "Walking directions") {
                fa("مسیر پیاده|پیاده روی|walking ; به|to|مسیریابی")
                en("walking directions|walk ; to")
                example(loc("مسیر پیاده به پارک رو نشون بده", "Walking directions to the park"))
                requireParam(ParamType.QUERY)
                intentUri = "walking"
            },
        )
        listOf(
            Quad("cafe", "کافه|قهوه", "cafes", "کافه‌های نزدیک"),
            Quad("restaurant", "رستوران|غذا", "restaurants", "رستوران‌های نزدیک"),
            Quad("gas", "پمپ بنزین|بنزین|پمپ گاز", "gas stations", "پمپ بنزین نزدیک"),
            Quad("pharmacy", "داروخانه", "pharmacies", "داروخانه نزدیک"),
            Quad("hospital", "بیمارستان|درمانگاه", "hospitals", "بیمارستان نزدیک"),
            Quad("atm", "عابربانک|خودپرداز|atm", "ATMs", "عابربانک نزدیک"),
            Quad("parking", "پارکینگ|پارکینگ خودرو", "parking", "پارکینگ نزدیک"),
            Quad("hotel", "هتل", "hotels", "هتل نزدیک"),
        ).forEach { q ->
            add(
                spec("maps.nearby.${q.id}", CommandCategory.LOCATION, ActionKind.NEARBY_SEARCH, "نزدیک‌ترین ${q.faLabel}", "Nearby ${q.enLabel}") {
                    fa("${q.fa} ; نزدیک|نزدیک‌ترین|nearby|نشون بده")
                    en("${q.en} ; nearby|near me|closest")
                    example(loc("${q.faLabel} رو نشون بده", "Find nearby ${q.enLabel}"))
                    intentUri = "https://www.google.com/maps/search/?api=1&query=${q.query}+near+me"
                },
            )
        }
    }

    private data class Quad(val id: String, val fa: String, val en: String, val faLabel: String) {
        val enLabel: String get() = en
        val query: String get() = en.replace(" ", "+")
    }

    private data class Triple3(val id: String, val fa: String, val url: String)
}
