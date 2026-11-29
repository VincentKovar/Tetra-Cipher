package com.example

import com.example.scanner.CipherClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CipherClassifierTest {

  private fun caesarShift(plain: String, shift: Int): String =
    plain
      .uppercase()
      .map { ch ->
        if (ch in 'A'..'Z') ('A' + ((ch - 'A' + shift) % 26)) else ch
      }
      .joinToString("")

  @Test
  fun detectsPolybius1To5Pairs() {
    val result = CipherClassifier.classify("23 15 31 31 34 44 15 44 42 11")
    assertTrue(result.isNotEmpty())
    assertEquals("polybius", result.first().cipherId)
    assertEquals("1-5", result.first().suggestedVariant)
  }

  @Test
  fun detectsHomophonicTwoDigitTokens() {
    val result = CipherClassifier.classify("84 19 42 07 63 91 28 55 73 12")
    assertTrue(result.isNotEmpty())
    assertEquals("homophonic", result.first().cipherId)
  }

  @Test
  fun detectsBaconianABAndMixedCase() {
    val pureAb = CipherClassifier.classify("AABAA ABBBB AABAA ABBAA ABAAA")
    assertTrue(pureAb.isNotEmpty())
    assertEquals("baconian", pureAb.first().cipherId)
    assertEquals(false, pureAb.first().isMixedCaseBacon)

    val mixed =
      CipherClassifier.classify("We MuSt FlEe ThE CiTy At OnCe BeFoRe DaWn")
    assertTrue(mixed.any { it.cipherId == "baconian" && it.isMixedCaseBacon })
  }

  @Test
  fun detectsCaesarShiftWithSuggestedShift() {
    val cipher =
      caesarShift(
        "THE QUICK BROWN FOX JUMPS OVER THE LAZY DOG NEAR RAVENNA AT DAWN",
        shift = 7,
      )
    val result = CipherClassifier.classify(cipher)
    assertTrue(result.isNotEmpty())
    assertEquals("caesar", result.first().cipherId)
    assertEquals(7, result.first().suggestedShift)
  }

  @Test
  fun detectsAtbashCipher() {
    val plain = "THE QUICK BROWN FOX JUMPS OVER THE LAZY DOG AT DAWN"
    val atbash =
      plain
        .map { ch -> if (ch in 'A'..'Z') ('Z' - (ch - 'A')) else ch }
        .joinToString("")
    val result = CipherClassifier.classify(atbash)
    assertTrue(result.any { it.cipherId == "atbash" })
  }

  @Test
  fun detectsTranspositionAndVigenere() {
    val transposed = "TUEOWOEHRZDTQCBXPOVLYGEIKRFJSEHAO"
    val transRes = CipherClassifier.classify(transposed)
    assertTrue(transRes.any { it.cipherId == "transposition" })

    val vigenere =
      "VPTNV FFKIS UQZML XBGPK RWTYE JDLNA VHQWE ZMCKP TRGYB SLWOD KQPFV"
    val vigRes = CipherClassifier.classify(vigenere)
    assertTrue(vigRes.any { it.cipherId == "vigenere" })
  }
}
