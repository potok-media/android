package potok.media.andoid

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform