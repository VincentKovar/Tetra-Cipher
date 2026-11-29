package com.example.scanner

import kotlin.math.max
import kotlin.math.roundToInt

data class CipherCandidate(
  val cipherId: String,
  val cipherName: String,
  val groupLabel: String,
  val confidencePct: Int,
  val reason: String,
  val suggestedShift: Int? = null,
  val suggestedVariant: String? = null,
  val isMixedCaseBacon: Boolean = false,
)

object CipherClassifier {
  private val engFreq =
    doubleArrayOf(
      8.17, 1.49, 2.78, 4.25, 12.70, 2.23, 2.02, 6.09, 6.97,
      0.15, 0.77, 4.03, 2.41, 6.75, 7.51, 1.93, 0.10, 5.99,
      6.33, 9.06, 2.76, 0.98, 2.36, 0.15, 1.97, 0.07,
    )

  fun classify(rawText: String): List<CipherCandidate> {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return emptyList()

    val candidates = mutableListOf<CipherCandidate>()
    val tokens = trimmed.split(Regex("[\\s,;]+")).filter { it.isNotEmpty() && it != "/" }
    val lettersOnly = trimmed.uppercase().filter { it in 'A'..'Z' }
    val n = lettersOnly.length

    // 1. Numeric / Coordinate pair detectors (Polybius 1-5, Polybius A-E, Homophonic)
    if (tokens.size >= 3) {
      val poly15Count = tokens.count { it.matches(Regex("[1-5]{2}")) }
      val polyAECount = tokens.count { it.uppercase().matches(Regex("[A-E]{2}")) }
      val twoDigitCount = tokens.count { it.matches(Regex("\\d{2}")) }

      if (poly15Count.toDouble() / tokens.size >= 0.65) {
        candidates +=
          CipherCandidate(
            cipherId = "polybius",
            cipherName = "Polybius Square",
            groupLabel = "II · Symbols & Shadows",
            confidencePct = 95,
            reason = "$poly15Count/${tokens.size} tokens are 1–5 coordinate pairs",
            suggestedVariant = "1-5",
          )
      } else if (twoDigitCount.toDouble() / tokens.size >= 0.65) {
        candidates +=
          CipherCandidate(
            cipherId = "homophonic",
            cipherName = "Homophonic Substitution",
            groupLabel = "IV · Patterns & Grids",
            confidencePct = 93,
            reason = "$twoDigitCount/${tokens.size} tokens are 2-digit numeric codes (00–99)",
          )
      }

      if (polyAECount.toDouble() / tokens.size >= 0.65) {
        candidates +=
          CipherCandidate(
            cipherId = "polybius",
            cipherName = "Polybius Square",
            groupLabel = "II · Symbols & Shadows",
            confidencePct = 92,
            reason = "$polyAECount/${tokens.size} tokens are A–E coordinate pairs",
            suggestedVariant = "A-E",
          )
      }
    } else if (trimmed.replace(" ", "").matches(Regex("[1-5]{6,}"))) {
      val digitsOnly = trimmed.replace(" ", "")
      if (digitsOnly.length % 2 == 0) {
        candidates +=
          CipherCandidate(
            cipherId = "polybius",
            cipherName = "Polybius Square",
            groupLabel = "II · Symbols & Shadows",
            confidencePct = 90,
            reason = "Even stream of digits strictly in 1–5 range",
            suggestedVariant = "1-5",
          )
      }
    }

    // 2. Baconian: pure A/B binary blocks OR irregular mid-word mixed capitalization
    if (n >= 10 && lettersOnly.all { it == 'A' || it == 'B' }) {
      candidates +=
        CipherCandidate(
          cipherId = "baconian",
          cipherName = "Baconian",
          groupLabel = "II · Symbols & Shadows",
          confidencePct = 96,
          reason = "Exclusive A/B letter sequence (${n / 5} five-bit groups)",
          suggestedVariant = "26",
        )
    } else if (hasIrregularMixedCase(trimmed)) {
      candidates +=
        CipherCandidate(
          cipherId = "baconian",
          cipherName = "Baconian",
          groupLabel = "II · Symbols & Shadows",
          confidencePct = 87,
          reason = "Mid-word mixed capitalization suggests hidden A/B formatting",
          suggestedVariant = "26",
          isMixedCaseBacon = true,
        )
    }

    // 3. Statistical letter analysis (Chi-squared & Index of Coincidence)
    if (n >= 6) {
      val counts = IntArray(26)
      for (ch in lettersOnly) counts[ch - 'A']++

      val unshiftedChiPerChar = chiSquared(counts, n, shift = 0) / n
      val atbashCounts = IntArray(26) { i -> counts[25 - i] }
      val atbashChiPerChar = chiSquared(atbashCounts, n, shift = 0) / n

      var bestShift = 1
      var bestShiftChi = Double.MAX_VALUE
      for (s in 1..25) {
        val c = chiSquared(counts, n, shift = s) / n
        if (c < bestShiftChi) {
          bestShiftChi = c
          bestShift = s
        }
      }

      if (bestShiftChi < 2.6 && bestShiftChi < unshiftedChiPerChar) {
        val pct = (96 - (bestShiftChi * 10)).roundToInt().coerceIn(72, 96)
        candidates +=
          CipherCandidate(
            cipherId = "caesar",
            cipherName = "Caesar Shift",
            groupLabel = "I · Imperial & Shifts",
            confidencePct = pct,
            reason = "Shift +$bestShift aligns closely with English frequencies",
            suggestedShift = bestShift,
          )
      }

      if (atbashChiPerChar < 2.6) {
        val pct = (94 - (atbashChiPerChar * 10)).roundToInt().coerceIn(70, 94)
        candidates +=
          CipherCandidate(
            cipherId = "atbash",
            cipherName = "Atbash",
            groupLabel = "I · Imperial & Shifts",
            confidencePct = pct,
            reason = "Mirror alphabet (A↔Z) closely matches English frequencies",
          )
      }

      val ioc = indexOfCoincidence(counts, n)
      val vowelCount = counts[0] + counts[4] + counts[8] + counts[14] + counts[20]
      val vowelRatio = vowelCount.toDouble() / n

      if (unshiftedChiPerChar < 2.4 && vowelRatio in 0.30..0.48) {
        candidates +=
          CipherCandidate(
            cipherId = "transposition",
            cipherName = "Rail Fence & Columnar",
            groupLabel = "IV · Patterns & Grids",
            confidencePct = 88,
            reason = "Natural English letter frequencies suggest letter reordering",
          )
      }

      if (n >= 10) {
        if (ioc >= 0.055) {
          candidates +=
            CipherCandidate(
              cipherId = "aristocrat",
              cipherName = "Simple Substitution",
              groupLabel = "IV · Patterns & Grids",
              confidencePct = 82,
              reason = "Index of Coincidence (${"%.3f".format(ioc)}) fits monoalphabetic cipher",
            )
          candidates +=
            CipherCandidate(
              cipherId = "affine",
              cipherName = "Affine",
              groupLabel = "I · Imperial & Shifts",
              confidencePct = 66,
              reason = "Monoalphabetic IoC (${"%.3f".format(ioc)}) may fit modular map",
            )
        } else {
          val estLen = estimateBestKeyLen(lettersOnly)
          candidates +=
            CipherCandidate(
              cipherId = "vigenere",
              cipherName = "Vigenère",
              groupLabel = "III · Courts & Keywords",
              confidencePct = 85,
              reason =
                "Flat IoC (${"%.3f".format(ioc)}) fits polyalphabetic key (~$estLen chars)",
            )
          candidates +=
            CipherCandidate(
              cipherId = "beaufort",
              cipherName = "Beaufort / Porta",
              groupLabel = "III · Courts & Keywords",
              confidencePct = 76,
              reason = "Flat polyalphabetic IoC (${"%.3f".format(ioc)})",
            )
          if (n % 2 == 0 && !lettersOnly.contains('J')) {
            candidates +=
              CipherCandidate(
                cipherId = "playfair",
                cipherName = "Playfair",
                groupLabel = "III · Courts & Keywords",
                confidencePct = 74,
                reason = "Even length (${n} chars) with no 'J' fits 5×5 Playfair digrams",
              )
          }
        }
      }
    }

    // Fallback defaults if input is very short or ambiguous
    if (candidates.isEmpty()) {
      candidates +=
        CipherCandidate(
          cipherId = "caesar",
          cipherName = "Caesar Shift",
          groupLabel = "I · Imperial & Shifts",
          confidencePct = 60,
          reason = "General short-text shift inspection & 25-shift brute force",
          suggestedShift = 3,
        )
      candidates +=
        CipherCandidate(
          cipherId = "aristocrat",
          cipherName = "Simple Substitution",
          groupLabel = "IV · Patterns & Grids",
          confidencePct = 55,
          reason = "Interactive tile substitution & word-pattern helper",
        )
      candidates +=
        CipherCandidate(
          cipherId = "vigenere",
          cipherName = "Vigenère",
          groupLabel = "III · Courts & Keywords",
          confidencePct = 50,
          reason = "Keyword Tabula Recta lookup",
        )
    }

    return candidates
      .distinctBy { it.cipherId }
      .sortedByDescending { it.confidencePct }
      .take(4)
  }

  private fun hasIrregularMixedCase(text: String): Boolean {
    val words = text.split(Regex("\\s+")).filter { word -> word.count { it.isLetter() } >= 3 }
    if (words.size < 2) return false
    var irregular = 0
    for (w in words) {
      val letters = w.filter { it.isLetter() }
      val tail = letters.drop(1)
      if (tail.any { it.isUpperCase() } && tail.any { it.isLowerCase() }) {
        irregular++
      }
    }
    return irregular >= max(2, words.size / 3)
  }

  private fun chiSquared(counts: IntArray, n: Int, shift: Int): Double {
    var sum = 0.0
    for (i in 0 until 26) {
      val observed = counts[(i + shift) % 26].toDouble()
      val expected = (engFreq[i] / 100.0) * n
      val diff = observed - expected
      sum += (diff * diff) / max(expected, 0.5)
    }
    return sum
  }

  private fun indexOfCoincidence(counts: IntArray, n: Int): Double {
    if (n <= 1) return 0.0
    var sum = 0.0
    for (c in counts) sum += c * (c - 1)
    return sum / (n.toDouble() * (n - 1))
  }

  private fun estimateBestKeyLen(letters: String): Int {
    if (letters.length < 12) return 3
    var bestLen = 3
    var bestIoc = 0.0
    for (len in 2..minOf(8, letters.length / 2)) {
      var total = 0.0
      for (offset in 0 until len) {
        val slice = StringBuilder()
        var idx = offset
        while (idx < letters.length) {
          slice.append(letters[idx])
          idx += len
        }
        val counts = IntArray(26)
        for (ch in slice) counts[ch - 'A']++
        total += indexOfCoincidence(counts, slice.length)
      }
      val avg = total / len
      if (avg > bestIoc) {
        bestIoc = avg
        bestLen = len
      }
    }
    return bestLen
  }
}
