package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class EmailDomainRepairTest {

    @Test
    fun `repairs single edit typo in brand label from card lines`() {
        val result = EmailDomainRepair.repair(
            email = "taro@dk.dahatsu.co.jp",
            website = "",
            lines = listOf("DAIHATSU MOTOR CO., LTD.", "DAIHATSU SALES", "taro@dk.dahatsu.co.jp")
        )
        assertEquals("taro@dk.daihatsu.co.jp", result)
    }

    @Test
    fun `keeps domain unchanged when single edit candidate has only one source`() {
        val result = EmailDomainRepair.repair(
            email = "taro@jp.fujitsu.com",
            website = "",
            lines = listOf("FUITSU TEN")
        )
        assertEquals("taro@jp.fujitsu.com", result)
    }

    @Test
    fun `repairs single edit typo when candidate appears in website host and one line`() {
        val result = EmailDomainRepair.repair(
            email = "info@fuitsu.co.jp",
            website = "https://www.fujitsu.com",
            lines = listOf("FUJITSU LIMITED")
        )
        assertEquals("info@fujitsu.co.jp", result)
    }

    @Test
    fun `repairs truncated domain from website host`() {
        val result = EmailDomainRepair.repair(
            email = "x@sub.mitsubishielec",
            website = "www.mitsubishielectric.co.jp",
            lines = emptyList()
        )
        assertEquals("x@sub.mitsubishielectric.co.jp", result)
    }

    @Test
    fun `keeps domain unchanged when brand label is already in tokens`() {
        val result = EmailDomainRepair.repair(
            email = "info@daihatsu.co.jp",
            website = "",
            lines = listOf("DAIHATSU", "daibatsu")
        )
        assertEquals("info@daihatsu.co.jp", result)
    }

    @Test
    fun `keeps domain unchanged when multiple distance-one candidates exist`() {
        val result = EmailDomainRepair.repair(
            email = "info@abxde.co.jp",
            website = "",
            lines = listOf("abcde", "abfde")
        )
        assertEquals("info@abxde.co.jp", result)
    }

    @Test
    fun `keeps domain unchanged when brand label length is under five`() {
        val resultWithTld = EmailDomainRepair.repair(
            email = "info@abxd.co.jp",
            website = "",
            lines = listOf("abcd")
        )
        assertEquals("info@abxd.co.jp", resultWithTld)

        val resultTruncated = EmailDomainRepair.repair(
            email = "x@sub.abcd",
            website = "www.abcde.co.jp",
            lines = emptyList()
        )
        assertEquals("x@sub.abcd", resultTruncated)
    }

    @Test
    fun `returns original email when empty or missing at sign`() {
        assertEquals("", EmailDomainRepair.repair("", "www.example.com", listOf("EXAMPLE")))
        assertEquals("invalid.email", EmailDomainRepair.repair("invalid.email", "www.example.com", listOf("EXAMPLE")))
    }

    @Test
    fun `ignores lines containing at sign when building tokens`() {
        val result = EmailDomainRepair.repair(
            email = "info@exmple.com",
            website = "",
            lines = listOf("other@example.com")
        )
        assertEquals("info@exmple.com", result)
    }

    @Test
    fun `preserves local part case when repairing domain`() {
        val result = EmailDomainRepair.repair(
            email = "John.Doe@fvesgroup.com",
            website = "https://www.FivesGroup.com/contact",
            lines = listOf("FivesGroup")
        )
        assertEquals("John.Doe@fivesgroup.com", result)
    }

    @Test
    fun `does not double count url line as second source`() {
        val result = EmailDomainRepair.repair(
            email = "info@ikonet.co.jp",
            website = "www.ikont.co.jp",
            lines = listOf("http://www.ikont.co.jp/")
        )
        assertEquals("info@ikonet.co.jp", result)
    }
}
