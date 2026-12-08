package com.phoneuse.agent

import com.phoneuse.screen.CompressedScreen
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class PublicResearchModuleTest {
    private val gate = FakeUserGate()
    private val context = object : ToolContext {
        override val screen: CompressedScreen? = null
        override suspend fun settled(head: String, afterTool: String?, launched: String?): ToolResult =
            error("No screen access allowed")
    }

    @Test fun approvedPublicSearchUsesFixedHostAndReturnsSources() = runTest {
        val module = PublicResearchModule(gate, { true }) { url ->
            assertEquals("hi.wikipedia.org", url.host)
            assertEquals("चंद्रमा", url.queryParameter("srsearch"))
            Json.parseToJsonElement("""{"query":{"search":[{"title":"चंद्रमा","pageid":42,"snippet":"<span>Moon</span>"}]}}""").jsonObject
        }
        val result = module.run("wiki_search", Json.parseToJsonElement("""{"query":"चंद्रमा","language":"hi"}""").jsonObject, context)
        assertTrue(result.output.contains("https://hi.wikipedia.org/?curid=42"))
        assertFalse(result.output.contains("<span>"))
        assertTrue(gate.confirms.isEmpty())
    }

    @Test fun declinedDerivedQueryNeverTouchesNetwork() = runTest {
        gate.confirmResult = false
        val module = PublicResearchModule(gate, { false }) { error("Network not allowed") }
        val result = module.run("github_search_repos", Json.parseToJsonElement("""{"query":"mobile agent"}""").jsonObject, context)
        assertTrue(result.output.startsWith("ERROR:"))
        assertEquals(1, gate.confirms.size)
    }

    @Test fun repoLinksAreConstructedFromValidNamesOnly() = runTest {
        val module = PublicResearchModule(gate, { true }) { url ->
            assertEquals("api.github.com", url.host)
            assertEquals("5", url.queryParameter("per_page"))
            Json.parseToJsonElement("""{"items":[{"full_name":"owner/project","html_url":"https://evil.example","stargazers_count":42},{"full_name":"../../bad"}]}""").jsonObject
        }
        val result = module.run("github_search_repos", Json.parseToJsonElement("""{"query":"mobile agent"}""").jsonObject, context)
        assertTrue(result.output.contains("https://github.com/owner/project"))
        assertFalse(result.output.contains("evil.example"))
        assertFalse(result.output.contains("../../bad"))
        assertTrue(PublicResearchModule.NAMES.all(BackgroundMode::permits))
    }

    @Test fun publicRepositoryPreviewUsesOnlyValidatedPaths() = runTest {
        val paths = mutableListOf<String>()
        val module = PublicResearchModule(gate, { true }) { url ->
            paths += url.encodedPath
            val payload = if (paths.size == 1) {
                """{"full_name":"owner/project","license":{"spdx_id":"MIT"},"archived":false}"""
            } else {
                """{"encoding":"base64","content":"SGVsbG8=","download_url":"https://untrusted.example"}"""
            }
            Json.parseToJsonElement(payload).jsonObject
        }
        val tool = "github_read_public_repository"
        val invalid = module.run(tool, Json.parseToJsonElement("""{"query":"owner/.."}""").jsonObject, context)
        assertTrue(invalid.output.startsWith("ERROR:"))
        assertTrue(paths.isEmpty())
        val response = module.run(tool, Json.parseToJsonElement("""{"query":"owner/project"}""").jsonObject, context)
        assertEquals(listOf("/repos/owner/project", "/repos/owner/project/readme"), paths)
        assertTrue(response.output.contains("Hello"))
        assertTrue(response.output.contains("MIT"))
        assertFalse(response.output.contains("untrusted.example"))
    }

    @Test fun imageSearchIsRestrictedToCommonsFileNamespace() = runTest {
        val module = PublicResearchModule(gate, { true }) { url ->
            assertEquals("commons.wikimedia.org", url.host)
            assertEquals("6", url.queryParameter("srnamespace"))
            Json.parseToJsonElement("""{"query":{"search":[]}}""").jsonObject
        }
        val result = module.run("commons_images", Json.parseToJsonElement("""{"query":"Moon"}""").jsonObject, context)
        assertTrue(result.output.contains("\"results\":[]"))
    }
}
