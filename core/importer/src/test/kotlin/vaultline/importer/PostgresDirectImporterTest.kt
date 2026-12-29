/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.importer

/**
 * Unit test buat parsing URI PostgreSQL (termasuk URL Neon & karakter encoded), nolak skema aneh, ngecek password di-zero habis dipakai, dan mastiin Redactor nyensor kredensial DB dari log.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.model.Redactor

class PostgresDirectImporterTest {
    @Test
    fun parseStandardPostgresqlUri() {
        val params = PgConnectionParams.parse(
            "postgresql://admin:s%40cret%21@ep-cool-sky-12345.us-east-2.aws.neon.tech:5432/teldrive_db?sslmode=require&schema=teldrive",
        )
        try {
            assertEquals("ep-cool-sky-12345.us-east-2.aws.neon.tech", params.host)
            assertEquals(5432, params.port)
            assertEquals("teldrive_db", params.database)
            assertEquals("admin", params.username)
            assertEquals("s@cret!", String(params.password))
            assertEquals("require", params.sslMode)
            assertEquals("teldrive", params.schemaOverride)
            assertFalse(params.toString().contains("s@cret!"))
        } finally {
            params.clearPassword()
            assertTrue(params.password.all { it == '\u0000' })
        }
    }

    @Test
    fun parseShortPostgresSchemeWithDefaults() {
        val params = PgConnectionParams.parse("postgres://user:pass@db.example.com/neondb")
        try {
            assertEquals("db.example.com", params.host)
            assertEquals(5432, params.port)
            assertEquals("neondb", params.database)
            assertEquals("require", params.sslMode)
            assertNull(params.schemaOverride)
        } finally {
            params.clearPassword()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectNonPostgresScheme() {
        PgConnectionParams.parse("mysql://user:pass@localhost/db")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectMissingCredentials() {
        PgConnectionParams.parse("postgresql://localhost:5432/db")
    }

    @Test
    fun redactorStripsPostgresUriCredentials() {
        val raw = "Failed connecting to postgresql://neon_owner:superSecretPw@ep-dark-lake.neon.tech/neondb?sslmode=require"
        val redacted = Redactor.redact(raw)
        assertFalse(redacted.contains("superSecretPw"))
        assertFalse(redacted.contains("neon_owner"))
        assertTrue(redacted.contains("postgresql://[REDACTED]"))
    }
}
