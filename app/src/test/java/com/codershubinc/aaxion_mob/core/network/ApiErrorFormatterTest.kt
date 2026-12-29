package com.codershubinc.aaxion_mob.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ApiErrorFormatterTest {

    @Test
    fun formatHttpErrorMapsMissingScopeUploadToPlainPermissionMessage() {
        val body = """{"error":"missing_scope","requiredScope":"WRITE_FILES","message":"Forbidden: requires scope 'WRITE_FILES'"}"""
        val msg = ApiErrorFormatter.formatHttpError(403, body, fallbackAction = "upload")
        assertEquals("You can't upload files with your current permissions.", msg)
        assertFalse(msg.contains("403"))
    }

    @Test
    fun formatHttpErrorMapsWriteFilesCreateDirAndReadHiddenAndShareAndAdmin() {
        val createDir = ApiErrorFormatter.formatHttpError(
            403,
            """{"error":"missing_scope","requiredScope":"WRITE_FILES"}""",
            fallbackAction = "create_dir"
        )
        assertEquals("You can't create folders with your current permissions.", createDir)

        val hidden = ApiErrorFormatter.formatHttpError(
            403,
            """{"error":"missing_scope","requiredScope":"READ_HIDDEN"}"""
        )
        assertEquals("You can't view hidden files with your current permissions.", hidden)

        val share = ApiErrorFormatter.formatHttpError(
            403,
            """{"error":"missing_scope","requiredScope":"READ_SHARE"}"""
        )
        assertEquals("You can't create share links with your current permissions.", share)

        val admin = ApiErrorFormatter.formatHttpError(
            403,
            """{"error":"forbidden_scope","requiredScope":"SYSTEM_ADMIN"}"""
        )
        assertEquals("Admin access is required for this action.", admin)
    }

    @Test
    fun formatHttpErrorHandlesPlainText403AndInferredScope() {
        val inferred = ApiErrorFormatter.formatHttpError(
            403,
            "Forbidden: missing required scope 'WRITE_MEDIA'",
            fallbackAction = "add_music"
        )
        assertEquals("You can't add or download new music with your current permissions.", inferred)

        val plainUpload = ApiErrorFormatter.formatHttpError(403, "", fallbackAction = "upload")
        assertEquals("You can't upload files with your current permissions.", plainUpload)
    }

    @Test
    fun formatHttpErrorHandlesAccountStatusErrors() {
        val pending = ApiErrorFormatter.formatHttpError(403, """{"error":"account_pending_approval"}""")
        assertEquals("Your account is awaiting admin approval.", pending)

        val disabled = ApiErrorFormatter.formatHttpError(403, """{"error":"account_disabled"}""")
        assertEquals("Your account has been disabled or suspended.", disabled)

        val maxDevices = ApiErrorFormatter.formatHttpError(403, """{"error":"max_devices_reached"}""")
        assertEquals("Maximum registered devices limit reached. Revoke an old device first.", maxDevices)

        val dirForbidden = ApiErrorFormatter.formatHttpError(403, """{"error":"directory_forbidden","message":"You don't have access to this directory."}""")
        assertEquals("You don't have access to this directory.", dirForbidden)
    }

    @Test
    fun formatHttpErrorHandles401SessionExpiryVersusLoginAnd500() {
        val expired = ApiErrorFormatter.formatHttpError(401, "")
        assertEquals("Your session expired. Please sign in again.", expired)

        val loginFail = ApiErrorFormatter.formatHttpError(
            401,
            """{"error":"Invalid credentials"}""",
            fallbackAction = "login"
        )
        assertEquals("Invalid credentials", loginFail)

        val serverErr = ApiErrorFormatter.formatHttpError(500, "")
        assertEquals("Server error occurred. Please try again later.", serverErr)
        assertFalse(serverErr.contains("500"))
    }
}
