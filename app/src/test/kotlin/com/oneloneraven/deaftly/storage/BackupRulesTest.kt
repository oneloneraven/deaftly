package com.oneloneraven.deaftly.storage

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackupRulesTest {
    private val storeRule = "include" to ("file" to "datastore/$TEMPLATE_STORE_FILE")
    private val chatsRule = "include" to ("file" to "chats/")

    private fun children(element: Element): List<Element> =
        (0 until element.childNodes.length).mapNotNull { element.childNodes.item(it) as? Element }

    private fun rule(element: Element) = element.tagName to (element.getAttribute("domain") to element.getAttribute("path"))

    private fun rules(element: Element) = children(element).map(::rule)

    private fun parse(name: String): Element =
        DocumentBuilderFactory
            .newInstance()
            .newDocumentBuilder()
            .parse(File("src/main/res", name))
            .documentElement

    @Test
    fun fullBackupIsOnlyEncryptedOrStraightToAnotherDevice() {
        val includes = children(parse("xml-v28/backup_rules.xml"))

        assertEquals(
            mapOf(
                "clientSideEncryption" to listOf(storeRule, chatsRule),
                "deviceToDeviceTransfer" to listOf(storeRule, chatsRule),
            ),
            includes.groupBy({ it.getAttribute("requireFlags") }, ::rule),
        )
    }

    @Test
    fun androidEightBacksUpNothingBecauseItCannotEncrypt() {
        assertEquals(listOf("include" to ("file" to "nothing-is-backed-up")), rules(parse("xml/backup_rules.xml")))
    }

    @Test
    fun cloudBackupAndDeviceTransferIncludeOnlyTheTemplateStoreAndKeptChats() {
        val sections = children(parse("xml/data_extraction_rules.xml"))

        assertEquals(listOf("cloud-backup", "device-transfer"), sections.map { it.tagName })
        sections.forEach { assertEquals(listOf(storeRule, chatsRule), rules(it)) }
    }

    @Test
    fun cloudBackupHappensOnlyWhenItCanBeEncrypted() {
        val cloud = children(parse("xml/data_extraction_rules.xml")).first()

        assertEquals("true", cloud.getAttribute("disableIfNoEncryptionCapabilities"))
    }

    @Test
    fun theManifestEnablesBackupWithTheseRules() {
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertTrue("""android:allowBackup="true"""" in manifest)
        assertTrue("@xml/backup_rules" in manifest && "@xml/data_extraction_rules" in manifest)
    }
}
