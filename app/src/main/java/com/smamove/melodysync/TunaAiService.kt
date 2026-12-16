package com.smamove.melodysync

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.net.URLEncoder

data class TunaProductBuyLink(
    val name: String,
    val amazonUrl: String,
    val flipkartUrl: String,
    val officialLabel: String,
    val officialUrl: String
)

data class TunaCoachResponse(
    val text: String,
    val saveableRiffTitle: String? = null,
    val saveableProgression: String? = null,
    val followUpSuggestions: List<String> = emptyList(),
    val products: List<TunaProductBuyLink> = emptyList()
)

object TunaAiService {
    private fun encodeQuery(q: String): String = URLEncoder.encode(q, "UTF-8")

    private fun buildBuyLinks(items: List<Triple<String, String, String>>): List<TunaProductBuyLink> {
        return items.map { (name, brandLabel, brandUrl) ->
            val enc = encodeQuery(name)
            TunaProductBuyLink(
                name = name,
                amazonUrl = "https://www.amazon.in/s?k=$enc",
                flipkartUrl = "https://www.flipkart.com/search?q=$enc",
                officialLabel = brandLabel,
                officialUrl = brandUrl
            )
        }
    }

    private val BRAND_SITES = mapOf(
        "Yamaha" to "https://in.yamaha.com/en/products/musical_instruments/guitars_basses/index.html",
        "Fender" to "https://www.fender.com/",
        "Taylor" to "https://www.taylorguitars.com/",
        "Ibanez" to "https://www.ibanez.com/",
        "Cordoba" to "https://www.cordobaguitars.com/"
    )

    fun generateInstantReply(
        prompt: String,
        userName: String,
        skillLevel: SkillLevel = SkillLevel.BEGINNER
    ): TunaCoachResponse {
        val lower = prompt.lowercase()
        val skillHint = when (skillLevel) {
            SkillLevel.BEGINNER -> "Keep fretting relaxed on open positions and focus on steady rhythm."
            SkillLevel.INTERMEDIATE -> "Mix in crisp barre transitions and dynamic palm-muting."
            SkillLevel.PROFESSIONAL -> "Explore upper-neck extensions, voice-leading, and syncopated accents."
        }

        // 1. Gear / Guitar / Shopping Recommendations
        if (listOf("buy", "recommend", "best guitar", "acoustic guitar", "electric guitar", "cordoba", "yamaha", "fender", "taylor", "ibanez", "price", "budget", "under ").any { lower.contains(it) }) {
            val products = when {
                lower.contains("classical") || lower.contains("nylon") || lower.contains("cordoba") -> buildBuyLinks(
                    listOf(
                        Triple("Cordoba C5 Classical Guitar", "Cordoba", BRAND_SITES.getValue("Cordoba")),
                        Triple("Yamaha C40 Classical Guitar", "Yamaha", BRAND_SITES.getValue("Yamaha"))
                    )
                )
                lower.contains("electric") || lower.contains("fender") || lower.contains("ibanez") -> buildBuyLinks(
                    listOf(
                        Triple("Fender Player Stratocaster", "Fender", BRAND_SITES.getValue("Fender")),
                        Triple("Ibanez GRG170DX Electric Guitar", "Ibanez", BRAND_SITES.getValue("Ibanez")),
                        Triple("Yamaha Pacifica 112V", "Yamaha", BRAND_SITES.getValue("Yamaha"))
                    )
                )
                else -> buildBuyLinks(
                    listOf(
                        Triple("Yamaha F280 Acoustic Guitar", "Yamaha", BRAND_SITES.getValue("Yamaha")),
                        Triple("Fender CD-60S Acoustic Guitar", "Fender", BRAND_SITES.getValue("Fender")),
                        Triple("Taylor GS Mini Acoustic", "Taylor", BRAND_SITES.getValue("Taylor"))
                    )
                )
            }
            return TunaCoachResponse(
                text = "Here are top studio-vetted picks for **$userName**—tap **Amazon**, **Flipkart**, or the **Official Brand Website** below to compare specs and prices:",
                followUpSuggestions = listOf("Warmup drill for new guitar", "Campfire chord progression"),
                products = products
            )
        }

        // 2. Neo-Soul / Jazz
        if (lower.contains("neo-soul") || lower.contains("jazz") || lower.contains("lofi") || lower.contains("lo-fi")) {
            return TunaCoachResponse(
                text = "Try this lush **Neo-Soul** groove in **G Major / E Minor** (`Am7 - D9 - Gmaj7 - Cmaj7`). Let the 7th and 9th extensions ring cleanly and use a relaxed **Island Groove** or fingerstyle thumb-pluck:",
                saveableRiffTitle = "Neo-Soul Velvet Groove",
                saveableProgression = "Am7 - D9 - Gmaj7 - Cmaj7",
                followUpSuggestions = listOf("Chord substitutes for C - G - Am - F", "10-minute fingerstyle warmup drill")
            )
        }

        // 3. DADGAD / Alternate Tunings
        if (lower.contains("dadgad") || lower.contains("drop d") || lower.contains("open g") || lower.contains("open d") || lower.contains("tuning")) {
            return TunaCoachResponse(
                text = "For a dreamy **DADGAD** (`D-A-D-G-A-D`) Celtic/ambient sound at **92 BPM**, let the top two open strings drone while sliding your index & ring fingers on the 4th and 3rd strings:\n\n**Progression:** `D - C - G - D` (keep high `A3` & `D4` ringing open!).",
                saveableRiffTitle = "Dreamy DADGAD Drift",
                saveableProgression = "D - C - G - D",
                followUpSuggestions = listOf("Open G blues progression", "10-minute fingerstyle warmup drill")
            )
        }

        // 4. Chord Substitutions
        if (lower.contains("substitut") || lower.contains("spice up") || lower.contains("c - g - am - f")) {
            return TunaCoachResponse(
                text = "Upgrade **C - G - Am - F** by swapping in **Major 7th** and **Add9** colors:\n\n• `C` → **Cmaj7** (airy, nostalgic)\n• `G` → **G6 / Em7** (smooth voice leading)\n• `Am` → **Am7** (warm minor color)\n• `F` → **Fmaj7** (effortless open-string ring, no barre needed!)",
                saveableRiffTitle = "Luminous Cmaj7 Lift",
                saveableProgression = "Cmaj7 - Em7 - Am7 - Fmaj7",
                followUpSuggestions = listOf("Neo-soul guitar progression in A minor", "Barre chord transition tips")
            )
        }

        // 5. Practice Drill / Warmup / Barre Tips
        if (lower.contains("warmup") || lower.contains("drill") || lower.contains("barre") || lower.contains("fingerstyle")) {
            return TunaCoachResponse(
                text = "**10-Minute Fingerstyle & Barre Warmup:**\n\n1. **Min 1–3:** Spider walk (frets `1-2-3-4`) at **72 BPM** with alternating `i-m` picking.\n2. **Min 4–7:** Slow **F → Bm → Am7 → G** switches—roll your index finger slightly onto its bony side for clean barre contact.\n3. **Min 8–10:** Practice the **Campfire** strumming pattern over `G - D - Em - C`.",
                saveableRiffTitle = "Warmup Flow",
                saveableProgression = "F - Am7 - Dm7 - G7",
                followUpSuggestions = listOf("Dreamy DADGAD riff idea at 92 BPM", "Blues progression in A")
            )
        }

        // 6. Scales & Modes
        if (lower.contains("scale") || lower.contains("mode") || lower.contains("dorian") || lower.contains("pentatonic") || lower.contains("solo")) {
            return TunaCoachResponse(
                text = "Over **Am7 - D9**, try **A Dorian** (`A - B - C - D - E - F# - G`)—that **F#** natural 6th gives a soulful, Santana-style lift over the `D9` chord! Hit `F#` on beat 1 when the chord changes to `D9`.",
                saveableRiffTitle = "A Dorian Jam",
                saveableProgression = "Am7 - D9 - Am7 - Em7",
                followUpSuggestions = listOf("Neo-soul guitar progression in A minor", "Blues progression in E")
            )
        }

        // 7. Custom Topic Songwriting Ideas (school, friends, rain, travel, night, love, etc.)
        if (lower.contains("song") || lower.contains("write") || lower.contains("idea") || lower.contains("about ") || lower.contains("rain") || lower.contains("friend") || lower.contains("school") || lower.contains("travel")) {
            val topic = prompt.replace(Regex("(?i)write a song about|song idea about|song about"), "").trim().ifBlank { "late-night drive" }
            val isMoody = listOf("rain", "night", "alone", "miss", "sad", "winter").any { lower.contains(it) }
            val prog = if (isMoody) "Em - Cmaj7 - G - D" else "G - D - Em7 - Cadd9"
            val title = if (isMoody) "Rainy Echoes ($topic)" else "Golden Hour ($topic)"
            return TunaCoachResponse(
                text = "Here's a custom songwriting spark for **$topic**:\n\n• **Vibe:** ${if (isMoody) "Reflective indie acoustic at 82 BPM" else "Uplifting sunlit acoustic at 100 BPM"}\n• **Verse Hook:** Start palm-muted on `$prog`, then open up the chorus with **Island Groove**.\n• **Lyric Seed:** *\"Strings still hum from the stories we told, chasing the rhythm before we get old.\"*",
                saveableRiffTitle = title,
                saveableProgression = prog,
                followUpSuggestions = listOf("Chord substitutes for C - G - Am - F", "Recommend an acoustic guitar")
            )
        }

        // 8. Blues
        if (lower.contains("blues")) {
            return TunaCoachResponse(
                text = "Classic **12-Bar Acoustic Blues in A** using dominant 7ths (`A7 - D7 - A7 - E7`). Use a **Percussive Chuck** on beats 2 & 4 for instant pocket:",
                saveableRiffTitle = "12-Bar Blues Pocket",
                saveableProgression = "A7 - D7 - A7 - E7",
                followUpSuggestions = listOf("A Dorian soloing tips", "Recommend a Fender electric guitar")
            )
        }

        // Default intelligent studio reply
        val defaultProg = when (skillLevel) {
            SkillLevel.BEGINNER -> "G - D - Em - C"
            SkillLevel.INTERMEDIATE -> "G - D - Em7 - Cadd9"
            SkillLevel.PROFESSIONAL -> "Am7 - D9 - Gmaj7 - Cmaj7"
        }
        return TunaCoachResponse(
            text = "Here's a tailored **$skillLevel** progression for **$userName** (`$defaultProg`). $skillHint Tap **Play** below to audition it with live fretboard morphing!",
            saveableRiffTitle = "Studio Acoustic Spark",
            saveableProgression = defaultProg,
            followUpSuggestions = listOf("Write a song about rain & friends", "Recommend an acoustic guitar")
        )
    }

    fun streamReply(
        context: Context,
        prompt: String,
        userName: String,
        tier: TunaModelTier,
        skillLevel: SkillLevel = SkillLevel.BEGINNER
    ): Flow<TunaCoachResponse> = flow {
        if (tier == TunaModelTier.LOW) {
            emit(generateInstantReply(prompt, userName, skillLevel))
            return@flow
        }

        // Try TunaBrainEngine for MEDIUM / HIGH tiers, with automatic Tuna Instant fallback
        var hadCloudOutput = false
        var lastText = ""
        try {
            TunaBrainEngine.selectModelTier(context, tier)
            TunaBrainEngine.streamReply(
                rawPrompt = prompt,
                userName = userName
            ).collect { reply ->
                hadCloudOutput = true
                lastText = reply.text
                emit(
                    TunaCoachResponse(
                        text = reply.text,
                        saveableRiffTitle = reply.saveableRiffTitle,
                        saveableProgression = reply.saveableProgression ?: extractProgressionFromText(reply.text),
                        followUpSuggestions = reply.followUpSuggestions.ifEmpty {
                            listOf("Playable chord progression", "Practice drill")
                        }
                    )
                )
            }
        } catch (_: Throwable) {
        }

        if (!hadCloudOutput || lastText.isBlank()) {
            emit(generateInstantReply(prompt, userName, skillLevel))
        }
    }

    private fun extractProgressionFromText(text: String): String? {
        val chordSeqRegex = Regex("\\b([A-G][#b]?(?:maj7|m7|m|7|9|sus4|add9)?(?:\\s*-\\s*[A-G][#b]?(?:maj7|m7|m|7|9|sus4|add9)?){2,5})\\b")
        return chordSeqRegex.find(text)?.groupValues?.getOrNull(1)
    }
}
