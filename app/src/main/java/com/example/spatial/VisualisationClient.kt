package com.example.spatial

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.security.cert.X509Certificate

/**
 * VisualisationClient — communicates with OpenClaw FastAPI Bridge.
 * Bypasses SSL validation to allow self-signed certificates from the VM.
 *
 * Endpoints:
 *   GET  /health
 *   POST /api/v1/chat    -> {"message": "...", "session_key": "user_123"}
 */
class VisualisationClient(var baseUrl: String = "https://20.163.1.31:8443") {

    companion object { 
        private const val TAG = "VisClient" 
        private const val API_KEY = "your_super_secret_api_key_for_external_app"
    }

    // Bypass SSL setup
    private val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
        override fun getAcceptedIssuers(): Array<X509Certificate>? = null
        override fun checkClientTrusted(certs: Array<X509Certificate>, authType: String) {}
        override fun checkServerTrusted(certs: Array<X509Certificate>, authType: String) {}
    })

    private val insecureSocketFactory by lazy {
        val sc = SSLContext.getInstance("TLS")
        sc.init(null, trustAllCerts, java.security.SecureRandom())
        sc.socketFactory
    }

    private fun setupConnection(urlStr: String, method: String): HttpURLConnection {
        val url = URL(urlStr)
        val conn = url.openConnection() as HttpURLConnection
        if (conn is HttpsURLConnection) {
            conn.sslSocketFactory = insecureSocketFactory
            conn.setHostnameVerifier { _, _ -> true }
        }
        conn.requestMethod = method
        conn.connectTimeout = 8000
        conn.readTimeout = 30000
        return conn
    }

    // ─── Connection test ─────────────────────────────────────────────────────

    suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
        try {
            val conn = setupConnection("$baseUrl/health", "GET")
            val ok = conn.responseCode == 200
            conn.disconnect()
            ok
        } catch (e: Exception) {
            Log.w(TAG, "ping failed: ${e.message}")
            false
        }
    }

    // ─── Goal → task tree ────────────────────────────────────────────────────

    suspend fun planGoal(goal: String): VisGraph? = withContext(Dispatchers.IO) {
        val prompt = """Decompose this goal into a spatial visualization task tree.
Goal: "$goal"

Return ONLY valid JSON (no markdown) in this exact format:
{"title":"...", "nodes":[{"id":1,"label":"...","type":"goal","parent":null,"group":0,"description":"..."},...],"edges":[{"from":1,"to":2,"weight":1.0},...]}

Types: goal (group 0), milestone (group 1), task (group 2), dependency (group 3).
Create 10-18 nodes. Parent field: null for root, parent node id for children. All ids unique ints starting at 1."""

        val response = postMessage(prompt) ?: return@withContext null
        parseGraph(response)
    }

    suspend fun planGoalAsCity(goal: String): CityGraph? = withContext(Dispatchers.IO) {
        val prompt = """Decompose this goal into a spatial city architecture.
Goal: "$goal"

Return ONLY valid JSON format with NO markdown wrapping:
{
  "name": "...",
  "districts": [
    {
      "id": 1,
      "label": "...",
      "buildingType": "TALL_TOWER", 
      "district": "FOUNDATION",  
      "floorCount": 5,           
      "description": "..."
    }
  ],
  "streets": [{"from": 1, "to": 2}]
}
Valid buildingTypes: SMALL_RESIDENTIAL, MID_COMMERCIAL, TALL_TOWER, CORNER_BUILDING, INFRASTRUCTURE.
Valid districts: FOUNDATION, OPERATIONS, EXPERIENCE, GROWTH.
Create 10-15 nodes. IDs must be sequential ints starting at 1."""

        val response = postMessage(prompt) ?: return@withContext null
        parseCityGraph(response)
    }

    // ─── Data query → knowledge graph ────────────────────────────────────────

    suspend fun queryKnowledgeGraph(query: String): VisGraph? = withContext(Dispatchers.IO) {
        val prompt = """Create a knowledge graph for the topic: "$query"

Return ONLY valid JSON (no markdown):
{"title":"...","nodes":[{"id":1,"label":"...","group":0,"description":"..."},...],"edges":[{"from":1,"to":2,"weight":1.0},...]}

Groups: 0=core concepts (blue), 1=methods (green), 2=data/tools (yellow), 3=hardware (red), 4=applications (white).
Create 15-22 nodes with meaningful relationships."""

        val response = postMessage(prompt) ?: return@withContext null
        parseGraph(response)
    }

    // ─── Direct Chat ─────────────────────────────────────────────────────────

    suspend fun chat(message: String, sessionKey: String): String? = withContext(Dispatchers.IO) {
        postMessage(message, sessionKey)
    }

    // ─── Core HTTP POST ──────────────────────────────────────────────────────

    private fun postMessage(message: String, sessionKey: String? = null): String? {
        val payload = JSONObject().apply {
            put("message", message)
            put("session_key", sessionKey ?: "vis_client_${System.currentTimeMillis()}")
        }.toString()

        val conn = setupConnection("$baseUrl/api/v1/chat", "POST")
        return try {
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("X-API-Key", API_KEY)
            conn.doOutput = true

            conn.outputStream.use { it.write(payload.toByteArray()) }

            if (conn.responseCode in 200..299) {
                val responseRaw = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(responseRaw)
                json.optString("response") 
                    ?: json.optString("text") 
                    ?: json.optString("content") 
                    ?: responseRaw
            } else {
                Log.w(TAG, "HTTP ${conn.responseCode} from /api/v1/chat")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "postMessage failed: ${e.message}")
            null
        } finally {
            conn.disconnect()
        }
    }

    // ─── JSON → VisGraph parser ───────────────────────────────────────────────

    fun parseGraph(rawJson: String): VisGraph? {
        return try {
            val clean = rawJson.trim()
                .removePrefix("```json").removePrefix("```")
                .removeSuffix("```").trim()

            val root  = JSONObject(clean)
            val title = root.optString("title", "AI Graph")

            val nodesArr = root.getJSONArray("nodes")
            val nodes = (0 until nodesArr.length()).map { i ->
                val n = nodesArr.getJSONObject(i)
                VisNode(
                    id          = n.getInt("id"),
                    label       = n.optString("label", "Node"),
                    group       = n.optInt("group", 0).coerceIn(0, 4),
                    parent      = if (n.isNull("parent")) null else n.optInt("parent"),
                    type        = n.optString("type", "data"),
                    description = n.optString("description", "")
                )
            }

            val edgesArr = root.getJSONArray("edges")
            val edges = (0 until edgesArr.length()).map { i ->
                val e = edgesArr.getJSONObject(i)
                VisEdge(
                    from   = e.getInt("from"),
                    to     = e.getInt("to"),
                    weight = e.optDouble("weight", 1.0).toFloat()
                )
            }

            VisGraph(nodes = nodes, edges = edges, title = title)
        } catch (e: Exception) {
            Log.e(TAG, "parseGraph failed: ${e.message}")
            null
        }
    }

    fun parseUserJson(json: String) = parseGraph(json)

    fun parseCityGraph(rawJson: String): CityGraph? {
        return try {
            val clean = rawJson.trim()
                .removePrefix("```json").removePrefix("```")
                .removeSuffix("```").trim()

            val root  = JSONObject(clean)
            val name  = root.optString("name", "AI City")

            val nodesArr = root.getJSONArray("districts")
            val districts = (0 until nodesArr.length()).map { i ->
                val n = nodesArr.getJSONObject(i)
                
                val bTypeStr = n.optString("buildingType", "SMALL_RESIDENTIAL")
                val bType = try { BuildingType.valueOf(bTypeStr) } catch (e:Exception) { BuildingType.SMALL_RESIDENTIAL }
                
                val dTypeStr = n.optString("district", "OPERATIONS")
                val dType = try { DistrictZone.valueOf(dTypeStr) } catch(e:Exception) { DistrictZone.OPERATIONS }

                CityNode(
                    id           = n.getInt("id"),
                    label        = n.optString("label", "Building"),
                    buildingType = bType,
                    district     = dType,
                    floorCount   = n.optInt("floorCount", 1).coerceIn(1, 10),
                    description  = n.optString("description", "")
                )
            }

            val edgesArr = root.optJSONArray("streets")
            val streets = mutableListOf<StreetEdge>()
            if (edgesArr != null) {
                for (i in 0 until edgesArr.length()) {
                    val e = edgesArr.getJSONObject(i)
                    streets.add(StreetEdge(from = e.getInt("from"), to = e.getInt("to")))
                }
            }

            CityGraph(name = name, districts = districts, streets = streets)
        } catch (e: Exception) {
            Log.e(TAG, "parseCityGraph failed: ${e.message}")
            // Fallback strategy if LLM returns old graph format
            val legacy = parseGraph(rawJson)
            if (legacy != null) legacyToCityGraph(legacy) else null
        }
    }
    
    // Backward compatibility helper
    private fun legacyToCityGraph(legacy: VisGraph): CityGraph {
        val districts = legacy.nodes.map { n ->
            val bType = when(n.complexity) {
                1 -> BuildingType.SMALL_RESIDENTIAL
                3 -> BuildingType.MID_COMMERCIAL
                5 -> BuildingType.TALL_TOWER
                else -> BuildingType.SMALL_RESIDENTIAL
            }
            val dType = when(n.group) {
                0 -> DistrictZone.FOUNDATION
                1 -> DistrictZone.OPERATIONS
                2 -> DistrictZone.EXPERIENCE
                else -> DistrictZone.GROWTH
            }
            CityNode(
                id = n.id, label = n.label, buildingType = bType, district = dType, floorCount = n.complexity, description = n.description
            )
        }
        val streets = legacy.edges.map { e -> StreetEdge(from = e.from, to = e.to) }
        return CityGraph(name = legacy.title, districts = districts, streets = streets)
    }
}
