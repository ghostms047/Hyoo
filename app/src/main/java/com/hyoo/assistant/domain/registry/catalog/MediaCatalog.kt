package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.MediaAction
import com.hyoo.assistant.domain.model.MediaCollection
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.SearchProvider
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/** Playback control, media search, camera and gallery. */
object MediaCatalog {

    fun commands(): List<CommandSpec> = listOf(
        spec("media.play", CommandCategory.MEDIA, ActionKind.MEDIA_CONTROL, "پخش", "Play") {
            fa("پخش کن|پلی کن|شروع پخش|ادامه بده|ذخیره پخش")
            en("play|resume|start playing|unpause")
            forbidFa("آهنگ", "موسیقی", "ویدیو", "یوتیوب", "متوقف", "مکث", "عوض", "تغییر", "بعدی", "قبلی")
            forbidEn("song", "music", "video", "youtube", "pause", "stop", "toggle", "next", "previous")
            example(loc("پخش رو ادامه بده", "Resume playback"))
            mediaAction = MediaAction.PLAY
            needs(Capability.NOTIFICATION_LISTENER)
        },
        spec("media.pause", CommandCategory.MEDIA, ActionKind.MEDIA_CONTROL, "مکث", "Pause") {
            fa("مکث|توقف پخش|متوقف|متوقف کن|نگه دار|pause")
            en("pause|hold|pause playback")
            example(loc("پخش رو متوقف کن", "Pause the music"))
            mediaAction = MediaAction.PAUSE
            needs(Capability.NOTIFICATION_LISTENER)
        },
        spec("media.toggle", CommandCategory.MEDIA, ActionKind.MEDIA_CONTROL, "توقف/پخش", "Play or pause") {
            fa("پخش و توقف|تاگل پخش|عوض کن|تغییر بده|play pause")
            en("play pause|toggle playback|toggle")
            example(loc("پخش رو عوض کن", "Toggle playback"))
            mediaAction = MediaAction.PLAY_PAUSE
            needs(Capability.NOTIFICATION_LISTENER)
        },
        spec("media.next", CommandCategory.MEDIA, ActionKind.MEDIA_CONTROL, "آهنگ بعدی", "Next track") {
            fa("بعدی|آهنگ بعد|ترک بعد|next")
            en("next|skip|next track|next song")
            example(loc("آهنگ بعدی رو بزن", "Play the next track"))
            mediaAction = MediaAction.NEXT
            needs(Capability.NOTIFICATION_LISTENER)
        },
        spec("media.previous", CommandCategory.MEDIA, ActionKind.MEDIA_CONTROL, "آهنگ قبلی", "Previous track") {
            fa("قبلی|آهنگ قبل|ترک قبل|previous")
            en("previous|prev|previous track|last song")
            example(loc("آهنگ قبلی رو بزن", "Play the previous track"))
            mediaAction = MediaAction.PREVIOUS
            needs(Capability.NOTIFICATION_LISTENER)
        },
        spec("media.stop", CommandCategory.MEDIA, ActionKind.MEDIA_CONTROL, "توقف پخش", "Stop playback") {
            fa("توقف پخش|پخش رو ببند|stop")
            en("stop playback|stop music|stop")
            example(loc("پخش رو ببند", "Stop the music"))
            mediaAction = MediaAction.STOP
            needs(Capability.NOTIFICATION_LISTENER)
        },
        spec("media.search.youtube", CommandCategory.MEDIA, ActionKind.MEDIA_SEARCH, "پخش آهنگ از یوتیوب", "Play a song from YouTube") {
            fa("یوتیوب|youtube ; آهنگ|موسیقی|ویدیو|song|music ; پخش کن|بذار|پیدا کن|play")
            en("youtube ; song|music|video ; play|find|search")
            example(loc("توی یوتیوب آهنگ بی‌کلام پخش کن", "Play a lo-fi song on YouTube"))
            requireParam(ParamType.QUERY)
            mediaAction = MediaAction.PLAY
            intentUri = "https://www.youtube.com/results?search_query={query}"
            intentPackage = "com.google.android.youtube"
        },
        spec("media.search.spotify", CommandCategory.MEDIA, ActionKind.MEDIA_SEARCH, "جستجو در اسپاتیفای", "Search Spotify") {
            fa("اسپاتیفای|spotify ; آهنگ|پخش|جستجو|search|play")
            en("spotify ; song|play|search")
            example(loc("توی اسپاتیفای آهنگ جستجو کن", "Search a song on Spotify"))
            requireParam(ParamType.QUERY)
            intentUri = "spotify:search:{query}"
            intentPackage = "com.spotify.music"
        },
        spec("media.musicapp.open", CommandCategory.MEDIA, ActionKind.OPEN_MUSIC_APP, "باز کردن پخش‌کننده موسیقی", "Open the music app") {
            fa("پخش‌کننده موسیقی|موزیک پلیر|پلیر موسیقی|پلیر پیش‌فرض|موزیک پلیر پیش‌فرض|پخش‌کننده پیش‌فرض ; باز کن|open")
            en("music player|music app|default music player|player ; open")
            example(loc("پخش‌کننده موسیقی پیش‌فرض رو باز کن", "Open my default music player"))
        },
        spec("media.song.play", CommandCategory.MEDIA, ActionKind.PLAY_SONG, "پخش آهنگ از گوشی", "Play a song on this device") {
            fa("آهنگ|اهنگ|ترک|موزیک|song|track ; پخش کن|بزن|پلی کن|play")
            en("song|track ; play")
            // "آهنگ بعدی" is transport control, not a search for a song.
            forbidFa("بعدی", "قبلی", "بعد", "قبل", "next", "previous", "skip")
            forbidEn("next", "previous", "prev", "skip")
            example(loc("آهنگ چشمات رو پخش کن", "Play the song Cheshmat"))
            requireParam(ParamType.QUERY)
            needs(Capability.MEDIA_AUDIO)
        },
        spec("media.playlist.show", CommandCategory.MEDIA, ActionKind.SHOW_PLAYLISTS, "پلی‌لیست‌ها", "Playlists") {
            fa("پلی لیست|پلی‌لیست|لیست پخش|پلی لیستام|پلی لیست هام|playlist ; باز کن|نشون بده|چی دارم|open|show|list")
            en("playlists|playlist ; open|show|list")
            example(loc("پلی لیست هام رو نشون بده", "Show my playlists"))
            needs(Capability.MEDIA_AUDIO)
        },
        spec("media.gallery.open", CommandCategory.MEDIA, ActionKind.OPEN_GALLERY, "باز کردن گالری", "Open the gallery") {
            fa("گالری|عکس‌ها|تصاویر|gallery ; باز کن|open|show")
            en("gallery|photos|pictures ; open|show")
            example(loc("گالری رو باز کن", "Open the gallery"))
        },
        spec("media.photos.recent", CommandCategory.MEDIA, ActionKind.SHOW_RECENT_PHOTOS, "آخرین عکس‌ها", "Recent photos") {
            fa("آخرین عکس‌ها|عکس‌های اخیر|عکس اخیر|recent photos|latest photos ; باز کن|نشون بده|open|show")
            en("recent photos|latest photos|last photo ; open|show")
            example(loc("آخرین عکس‌هامو باز کن", "Open my latest photos"))
            needs(Capability.MEDIA_IMAGES)
        },
        spec("media.camera.open", CommandCategory.CAMERA, ActionKind.OPEN_CAMERA, "باز کردن دوربین", "Open the camera") {
            fa("دوربین|camera ; باز کن|open|روشن کن")
            en("camera ; open|launch|start")
            example(loc("دوربین رو باز کن", "Open the camera"))
        },
        spec("media.camera.selfie", CommandCategory.CAMERA, ActionKind.OPEN_CAMERA, "دوربین سلفی", "Selfie camera") {
            fa("سلفی|دوربین جلو|selfie ; باز کن|بگیر|open")
            en("selfie|front camera ; open|take")
            example(loc("دوربین سلفی رو باز کن", "Open the selfie camera"))
            intentUri = "selfie"
        },
        spec("media.camera.video", CommandCategory.CAMERA, ActionKind.OPEN_CAMERA, "دوربین فیلم‌برداری", "Video camera") {
            fa("فیلم‌برداری|ضبط ویدیو|دوربین ویدیو|video ; باز کن|شروع|open|record")
            en("video camera|record video|video mode ; open|start")
            example(loc("حالت فیلم‌برداری رو باز کن", "Open video mode"))
            intentAction = "android.media.action.VIDEO_CAPTURE"
        },
        spec("media.camera.photo", CommandCategory.CAMERA, ActionKind.OPEN_CAMERA, "گرفتن عکس", "Take a photo") {
            fa("عکس بگیر|عکس گرفتن|take photo|take picture")
            en("take a photo|take a picture|capture photo|snap")
            example(loc("یه عکس بگیر", "Take a photo"))
            intentAction = "android.media.action.STILL_IMAGE_CAMERA"
        },
        spec("media.videos.show", CommandCategory.MEDIA, ActionKind.SHOW_MEDIA_COLLECTION, "نمایش ویدیوها", "Show videos") {
            fa("ویدیوها|فیلم‌ها|videos ; نشون بده|باز کن|show")
            en("videos|movies ; show|open")
            example(loc("ویدیوهامو نشون بده", "Show my videos"))
            mediaCollection = MediaCollection.VIDEOS
            needs(Capability.MEDIA_IMAGES)
        },
        spec("media.audio.show", CommandCategory.MEDIA, ActionKind.SHOW_MEDIA_COLLECTION, "نمایش فایل‌های صوتی", "Show audio files") {
            fa("فایل‌های صوتی|آهنگ‌های ذخیره شده|audio ; نشون بده|show")
            en("audio files|songs on device ; show|list")
            example(loc("فایل‌های صوتی رو نشون بده", "Show my audio files"))
            mediaCollection = MediaCollection.AUDIO
            needs(Capability.MEDIA_AUDIO)
        },
        spec("media.share.lastphoto", CommandCategory.MEDIA, ActionKind.SHARE_LAST_PHOTO, "اشتراک آخرین عکس", "Share the last photo") {
            fa("آخرین عکس|آخرین عکسم|عکس اخیر|عکس اخیرم ; اشتراک|بفرست|share|send")
            en("last photo|latest photo ; share|send")
            example(loc("آخرین عکسم رو بفرست", "Share my last photo"))
            needs(Capability.MEDIA_IMAGES)
        },
        spec("media.youtube.search", CommandCategory.MEDIA, ActionKind.YOUTUBE_SEARCH, "جستجو در یوتیوب", "Search YouTube") {
            fa("یوتیوب|youtube ; جستجو|سرچ|search|پیدا کن")
            en("youtube ; search|find")
            example(loc("توی یوتیوب ماینکرفت رو سرچ کن", "Search Minecraft on YouTube"))
            requireParam(ParamType.QUERY)
            searchProvider = SearchProvider.YOUTUBE
        },
    )
}
