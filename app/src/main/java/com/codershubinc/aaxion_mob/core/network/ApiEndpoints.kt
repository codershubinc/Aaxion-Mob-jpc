package com.codershubinc.aaxion_mob.core.network

/**
 * Centralized API route definitions and endpoint constants for the Aaxion Server.
 */
object ApiEndpoints {

    const val API_PREFIX = "/api/"
    const val API_V1_PREFIX = "/api/v1"
    const val PING = "/api/v1/ping"

    // ==========================================
    // Authentication
    // ==========================================
    object AUTH {
        const val LOGIN = "/api/v1/auth/login"
        const val REGISTER = "/api/v1/auth/register"
        const val LOGOUT = "/api/v1/auth/logout"
        const val ME = "/api/v1/auth/me"
        const val SESSIONS = "/api/v1/auth/sessions"
        const val SESSIONS_REVOKE_OTHERS = "/api/v1/auth/sessions/revoke-others"
        const val DEVICES = "/api/v1/auth/devices"
        const val TOKEN_GENERATE = "/api/v1/auth/token/generate"
        const val TOKEN_REMOVE = "/api/v1/auth/token/remove"
    }

    object PERMISSIONS {
        const val CATALOG = "/api/v1/permissions/catalog"
        const val REQUESTS = "/api/v1/permissions/requests"
    }

    object NOTIFICATIONS {
        const val LIST = "/api/v1/notifications"
        const val READ_ALL = "/api/v1/notifications/read-all"
    }

    object USERS {
        const val BASE = "/api/v1/users"
    }

    object ADMIN {
        const val USERS = "/api/v1/admin/users"
        const val SESSIONS = "/api/v1/admin/sessions"
        const val PERMISSION_REQUESTS = "/api/v1/admin/permission-requests"
        const val DB_BACKUP = "/api/v1/admin/db-backup"
    }

    // ==========================================
    // Files & Directories
    // ==========================================
    object FILES {
        const val ACCESSIBLE_DIRS = "/api/v1/files/accessible-dirs"
        const val VIEW = "/api/v1/files/view"
        const val CREATE_DIR = "/api/v1/files/directory/create"
        const val UNZIP = "/api/v1/files/unzip"
        const val UPLOAD = "/api/v1/files/upload"
        const val DOWNLOAD = "/api/v1/files/download"
        const val STREAM = "/api/v1/files/stream"
        const val DELETE = "/api/v1/files/delete"
        const val RENAME = "/api/v1/files/rename"
        const val MOVE = "/api/v1/files/move"
        const val COPY = "/api/v1/files/copy"
        const val SEARCH = "/api/v1/files/search"
        const val THUMBNAIL = "/api/v1/images/thumbnail"
        const val VIEW_IMAGE = "/api/v1/images/view"
        const val SHARE_REQUEST = "/api/v1/share/temp/request"
        const val SHARE_DOWNLOAD = "/api/v1/share/temp"
    }

    // ==========================================
    // Images
    // ==========================================
    object IMAGES {
        const val THUMBNAIL = "/api/v1/images/thumbnail"
        const val THUMB = "/api/v1/images/thumb"
        const val VIEW = "/api/v1/images/view"
    }

    // ==========================================
    // Temporary File Sharing
    // ==========================================
    object SHARE {
        const val TEMP = "/api/v1/share/temp"
        const val REQUEST = "/api/v1/share/temp/request"
        const val MANAGE = "/api/v1/share/temp/manage"
    }

    // ==========================================
    // Anonymous & Token-based Uploads
    // ==========================================
    object TOKENS {
        const val GENERATE = "/api/v1/anonymous/token/generate"
        const val REVOKE = "/api/v1/anonymous/token/revoke"
        const val LIST = "/api/v1/anonymous/tokens"
        const val INFO = "/api/v1/anonymous/token/info"
        const val VALIDATE = "/api/v1/anonymous/token/validate"
        const val GUEST_UPLOAD_FILE = "/api/v1/anonymous/upload"
        const val GUEST_UPLOAD_CHUNK_START = "/api/v1/anonymous/upload/chunk/start"
        const val GUEST_UPLOAD_CHUNK = "/api/v1/anonymous/upload/chunk"
        const val GUEST_UPLOAD_CHUNK_COMPLETE = "/api/v1/anonymous/upload/chunk/complete"
    }

    // ==========================================
    // File Chunked Upload
    // ==========================================
    object CHUNKS {
        const val START = "/api/v1/files/upload/chunk/start"
        const val UPLOAD = "/api/v1/files/upload/chunk"
        const val COMPLETE = "/api/v1/files/upload/chunk/complete"
    }

    // ==========================================
    // System Information & Health
    // ==========================================
    object SYSTEM {
        const val PING = "/api/v1/ping"
        const val INFO = "/api/v1/system/info"
        const val NETWORK = "/api/v1/system/network"
        const val GET_ROOT_PATH = "/api/v1/system/root-path"
        const val STORAGE = "/api/v1/system/storage"
    }

    // ==========================================
    // Music
    // ==========================================
    object MUSIC {
        const val LIST = "/api/v1/music"
        const val GET = "/api/v1/music/get"
        const val SEARCH = "/api/v1/music/search"
        const val ADD = "/api/v1/music/add"
        const val UPDATE = "/api/v1/music/update"
        const val STREAM = "/api/v1/music/stream"
        const val SUBS = "/api/v1/music/subs"
        const val SUBS_STREAM = "/api/v1/music/subs/stream"
        const val SUBS_DOWNLOAD = "/api/v1/music/subs/download"
    }

    // ==========================================
    // Music Stats & Cross-Device Telemetry Sync
    // ==========================================
    object MUSIC_STATS {
        const val SYNC = "/api/v1/music/stats/sync"
        const val PULL = "/api/v1/music/stats/pull"
        const val SUMMARY = "/api/v1/music/stats/summary"
        const val TRACKS = "/api/v1/music/stats/tracks"
        const val PLAYS = "/api/v1/music/stats/plays"
        const val DAILY = "/api/v1/music/stats/daily"
        const val LIVE = "/api/v1/music/stats/live"
        const val ARTWORK = "/api/v1/music/stats/artwork"
        const val ARTIST_IMAGE = "/api/v1/music/stats/artist-image"
        const val BACKUP = "/api/v1/music/stats/backup"
        const val RESTORE = "/api/v1/music/stats/restore"
        const val IMPORT_SYNKER = "/api/v1/music/stats/import/synker"
        const val WS = "/api/v1/music/stats/ws"
    }

    // ==========================================
    // Cross-Device Video / Continue Playing Sync
    // ==========================================
    object PLAYBACK {
        const val SYNC = "/api/v1/playback/sync"
        const val STATE = "/api/v1/playback/state"
        const val DELETE_STATE = "/api/v1/playback/state"
        const val QUEUE = "/api/v1/playback/queue"
    }

    // ==========================================
    // IMDb / OMDb Metadata Cache (Server-Managed)
    // ==========================================
    object IMDB {
        const val CACHE = "/api/v1/imdb/cache"
        const val CACHE_CUSTOM = "/api/v1/imdb/cache/custom"
    }

    // ==========================================
    // Watch Library (Scrobbler & Watch Tracker)
    // ==========================================
    object WATCH_LIBRARY {
        const val DEFAULT_BASE_URL = "http://10.0.2.2:3001"
        const val LIBRARY = "/api/library"
        const val SCROBBLE = "/api/webhooks/scrobble"
        const val IMDB_CHECK = "/api/imdb/"
        const val MOVIES = "/api/movies"
        const val SERIES = "/api/series"
        const val SEARCH = "/api/search"
        const val LAST_SEEN = "/api/last-seen"
        const val STATS = "/api/stats"
        const val RANDOM = "/api/random"
        const val BATCH = "/api/library/batch"
        const val EXPORT = "/api/library/export"
    }

    /**
     * Resolves a fully-qualified URL for baseUrl and endpoint.
     */
    fun url(baseUrl: String, endpoint: String): String {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanEndpoint = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
        return "$cleanBase$cleanEndpoint"
    }

    /**
     * Returns the ping endpoint URL for the given baseUrl.
     */
    fun pingUrl(baseUrl: String): String = url(baseUrl, PING)
}

typealias API_ENDPOINTS = ApiEndpoints
