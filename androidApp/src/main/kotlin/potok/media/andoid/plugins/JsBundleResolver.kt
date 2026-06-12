package potok.media.andoid.plugins

import io.ktor.client.statement.*
import io.ktor.client.request.*
import potok.media.andoid.network.ApiClient
import java.net.URI

class JsBundleResolver(private val apiClient: ApiClient) {
    suspend fun resolveJsBundle(
        baseUrl: String,
        relativePath: String,
        fetchedUrls: MutableSet<String> = mutableSetOf()
    ): String {
        val baseUri = URI(baseUrl)
        val absoluteUrl = baseUri.resolve(relativePath).toString()

        if (!fetchedUrls.add(absoluteUrl)) {
            return ""
        }

        val response = apiClient.client.get(absoluteUrl)
        if (response.status.value != 200) {
            throw java.io.IOException("Failed to load script $absoluteUrl: HTTP ${response.status}")
        }
        val jsCodeStr = response.bodyAsText()
        if (jsCodeStr.trim().startsWith("<")) {
            throw java.io.IOException("Failed to load script $absoluteUrl: received HTML instead of JavaScript")
        }

        var jsCode = jsCodeStr

        val importRegex = Regex("""import\s+([\w\s{},*]+)\s+from\s+['"]([^'"]+)['"]\s*;?""")
        val matches = importRegex.findAll(jsCode).toList()

        var resolvedPrefixes = ""

        for (match in matches) {
            val importPath = match.groupValues[2]
            val fullImportLine = match.value

            if (importPath == "potok-sdk") {
                jsCode = jsCode.replace(fullImportLine, "")
            } else {
                val resolvedCode = resolveJsBundle(absoluteUrl, importPath, fetchedUrls)
                resolvedPrefixes += resolvedCode + "\n"
                jsCode = jsCode.replace(fullImportLine, "")
            }
        }

        jsCode = jsCode.replace(Regex("""export\s+default\s+"""), "")
        jsCode = jsCode.replace(Regex("""export\s+(class|function|const|let|var|async)\s+"""), "$1 ")
        jsCode = jsCode.replace(Regex("""export\s*\{[^}]*\}\s*;?"""), "")
        
        // Convert destructuring assignments from const/let to var to support simple concatenated bundling without identifier clashes
        jsCode = jsCode.replace(Regex("""\b(const|let)\s*\{"""), "var {")

        return resolvedPrefixes + jsCode
    }
}
