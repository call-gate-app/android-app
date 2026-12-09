package app.callgate.android

import app.callgate.android.modules.calls.isUssdCode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UssdCodeTest {
    @Test
    fun acceptsUssdCodes() {
        listOf("*123#", "#144*232*12121#", "*#06#", "##002#").forEach {
            assertTrue(it, isUssdCode(it))
        }
    }

    @Test
    fun rejectsEverythingElse() {
        listOf("", "#", "+23276123456", "123#", "*123", "*12a#", "tel:*123#", "*123# ").forEach {
            assertFalse(it, isUssdCode(it))
        }
    }
}
