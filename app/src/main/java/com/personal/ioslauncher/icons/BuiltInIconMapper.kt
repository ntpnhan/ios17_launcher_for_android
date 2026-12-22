package com.personal.ioslauncher.icons

object BuiltInIconMapper {
    const val KEY_DYNAMIC_CALENDAR = "DYNAMIC_CALENDAR"
    const val KEY_DYNAMIC_CLOCK = "DYNAMIC_CLOCK"

    const val KEY_PHONE = "phone"
    const val KEY_MESSAGES = "messages"
    const val KEY_CONTACTS = "contacts"
    const val KEY_CAMERA = "camera"
    const val KEY_GALLERY = "gallery"
    const val KEY_SETTINGS = "settings"
    const val KEY_CALCULATOR = "calculator"
    const val KEY_NOTES = "notes"
    const val KEY_BROWSER = "browser"
    const val KEY_MAPS = "maps"
    const val KEY_MUSIC = "music"
    const val KEY_WEATHER = "weather"
    const val KEY_FILES = "files"
    const val KEY_STORE = "store"
    const val KEY_MAIL = "mail"
    const val KEY_RECORDER = "recorder"

    fun resolveKey(packageName: String, activityName: String = "", label: String = ""): String? {
        val pkg = packageName.lowercase()
        val cls = activityName.lowercase()
        val lbl = label.lowercase()

        return when {
            pkg == "com.android.deskclock" || pkg == "com.google.android.deskclock" ||
                pkg.contains(".clock") || cls.contains("deskclock") || lbl == "đồng hồ" || lbl == "clock" ->
                KEY_DYNAMIC_CLOCK

            pkg == "com.google.android.calendar" || pkg == "com.android.calendar" ||
                pkg.contains(".calendar") || lbl == "lịch" || lbl == "calendar" ->
                KEY_DYNAMIC_CALENDAR

            pkg.contains("dialer") || pkg.contains(".phone") || pkg.contains("telecom") ||
                pkg == "com.google.android.dialer" || lbl == "điện thoại" || lbl == "phone" ->
                KEY_PHONE

            pkg.contains("messaging") || pkg.contains(".mms") || pkg.contains("sms") ||
                pkg == "com.google.android.apps.messaging" || lbl == "tin nhắn" || lbl == "messages" ->
                KEY_MESSAGES

            pkg.contains("contacts") || lbl == "danh bạ" ->
                KEY_CONTACTS

            pkg.contains("camera") || cls.contains("cameraactivity") || lbl == "máy ảnh" || lbl == "camera" ->
                KEY_CAMERA

            pkg.contains("gallery") || pkg == "com.google.android.apps.photos" ||
                pkg.contains("photos") || lbl == "ảnh" || lbl == "bộ sưu tập" || lbl == "photos" ->
                KEY_GALLERY

            pkg == "com.android.settings" || lbl == "cài đặt" || lbl == "settings" ->
                KEY_SETTINGS

            pkg.contains("calculator") || lbl == "máy tính" ->
                KEY_CALCULATOR

            pkg.contains("keep") || pkg.contains("notes") || pkg.contains("memo") ||
                lbl == "ghi chú" || lbl == "notes" ->
                KEY_NOTES

            pkg == "com.android.chrome" || pkg.contains("browser") || pkg.contains("coccoc") ||
                lbl == "trình duyệt" ->
                KEY_BROWSER

            pkg == "com.google.android.apps.maps" || pkg.contains(".maps") || lbl == "bản đồ" || lbl == "maps" ->
                KEY_MAPS

            pkg.contains("youtube.music") || pkg.contains(".music") || pkg.contains("mediaplayer") ||
                lbl == "nhạc" || lbl == "âm nhạc" ->
                KEY_MUSIC

            pkg.contains("weather") || lbl == "thời tiết" ->
                KEY_WEATHER

            pkg.contains("documentsui") || pkg.contains("filemanager") || pkg.contains("nbu.files") ||
                lbl == "tệp" || lbl == "quản lý tệp" || lbl == "files" ->
                KEY_FILES

            pkg == "com.android.vending" || lbl == "ch play" || lbl == "play store" ->
                KEY_STORE

            pkg == "com.google.android.gm" || pkg.contains(".email") || pkg.contains("outlook") ||
                lbl == "gmail" || lbl == "email" ->
                KEY_MAIL

            pkg.contains("soundrecorder") || pkg.contains("recorder") || lbl == "ghi âm" ->
                KEY_RECORDER

            else -> null
        }
    }
}
