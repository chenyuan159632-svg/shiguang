package com.shiguang.app.domain.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 邮箱的规范化与脱敏。登录只有邮箱 + 一次性验证码，所以这里只要判断「像不像邮箱」，
 * 但「大小写统一」「首尾空白」这两件事必须做对：否则同一个邮箱会注册出两个账号。
 */
class EmailAddressTest {

    @Test
    fun trimsAndLowercases() {
        assertEquals("writer@qq.com", EmailAddress.normalize("  Writer@QQ.com "))
        assertEquals("a.b+c@mail.example.com", EmailAddress.normalize("A.B+C@Mail.Example.COM"))
    }

    @Test
    fun acceptsOrdinaryAddresses() {
        assertEquals("a@b.co", EmailAddress.normalize("a@b.co"))
        assertEquals("me@163.com", EmailAddress.normalize("me@163.com"))
        assertEquals("me@qq.com.cn", EmailAddress.normalize("me@qq.com.cn"))
    }

    @Test
    fun rejectsWhatIsNotAnAddress() {
        assertNull(EmailAddress.normalize(""))
        assertNull(EmailAddress.normalize("12345"))
        assertNull(EmailAddress.normalize("writer"))
        assertNull(EmailAddress.normalize("writer@qq"))
        assertNull(EmailAddress.normalize("writer@@qq.com"))
        assertNull(EmailAddress.normalize("two words@qq.com"))
        assertNull(EmailAddress.normalize("a@b.c"))
    }

    @Test
    fun rejectsDotsThatWouldMakeTwoAccountsLookAlike() {
        assertNull(EmailAddress.normalize(".writer@qq.com"))
        assertNull(EmailAddress.normalize("writer.@qq.com"))
        assertNull(EmailAddress.normalize("wri..ter@qq.com"))
    }

    @Test
    fun refusesAbsurdlyLongInput() {
        val long = "a".repeat(250) + "@qq.com"
        assertNull(EmailAddress.normalize(long))
    }

    @Test
    fun maskingKeepsTheDomainAndEnoughOfTheLocalPart() {
        assertEquals("wr***@qq.com", maskedEmail("writer@qq.com"))
        assertEquals("ab***@qq.com", maskedEmail("abc@qq.com"))
        assertEquals("b***@qq.com", maskedEmail("bo@qq.com"))
        assertEquals("a***@qq.com", maskedEmail("a@qq.com"))
    }

    @Test
    fun maskingLeavesSomethingThatIsNotAnAddressAlone() {
        assertEquals("no-at-sign", maskedEmail("no-at-sign"))
        assertEquals("@qq.com", maskedEmail("@qq.com"))
    }
}
