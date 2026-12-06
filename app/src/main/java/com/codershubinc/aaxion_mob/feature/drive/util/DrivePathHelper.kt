package com.codershubinc.aaxion_mob.feature.drive.util

object DrivePathHelper {
    /**
     * Normalizes a directory path by trimming whitespace and removing trailing slashes.
     * Ensures root "/" is consistently represented as "/".
     */
    fun normalizePath(path: String): String {
        val trimmed = path.trim()
        if (trimmed.isEmpty() || trimmed == "/") return "/"
        return trimmed.trimEnd('/')
    }

    /**
     * Returns true if the user can navigate up to a parent directory (i.e. not at root).
     */
    fun canNavigateUp(currentPath: String): Boolean {
        val normalized = normalizePath(currentPath)
        return normalized != "/" && normalized.isNotEmpty()
    }

    /**
     * Returns the parent directory path for a given directory path.
     * e.g., "/Movies/Action" -> "/Movies", "/Movies" -> "/", "/" -> "/"
     */
    fun getParentPath(currentPath: String): String {
        val normalized = normalizePath(currentPath)
        if (normalized == "/" || normalized.isEmpty()) return "/"
        return normalized.substringBeforeLast("/", "").ifEmpty { "/" }
    }

    /**
     * Returns true if [ancestor] is an ancestor directory of [path].
     * e.g., ancestor="/Movies", path="/Movies/Action" -> true
     *       ancestor="/Movies", path="/Series" -> false
     *       ancestor="/Movies", path="/Movies" -> false (same directory)
     */
    fun isAncestor(ancestor: String, path: String): Boolean {
        val normAncestor = normalizePath(ancestor)
        val normPath = normalizePath(path)
        if (normAncestor == normPath) return false
        if (normAncestor == "/") return true
        return normPath.startsWith("$normAncestor/")
    }
}
