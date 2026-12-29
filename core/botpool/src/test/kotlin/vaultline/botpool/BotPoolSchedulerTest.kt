/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.botpool

/**
 * Unit test singkat buat mastiin BotPoolScheduler nggak ngebolehin promote admin ke-51 di channel Telegram.
 */

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BotPoolSchedulerTest {
    @Test
    fun `fifty admin ceiling is enforced strictly`() {
        assertTrue(BotPoolScheduler.canPromoteAnotherAdmin(49))
        assertFalse(BotPoolScheduler.canPromoteAnotherAdmin(50))
        assertFalse(BotPoolScheduler.canPromoteAnotherAdmin(52))
    }
}
