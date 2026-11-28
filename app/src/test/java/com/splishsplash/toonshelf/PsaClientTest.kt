package com.splishsplash.toonshelf

import com.splishsplash.toonshelf.collection.PsaClient
import com.splishsplash.toonshelf.data.CardGame
import com.splishsplash.toonshelf.data.Grader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shapes follow PSA's published swagger (api.psacard.com/publicapi/swagger.json); values are made up. */
class PsaClientTest {
    private fun cert(brand: String, category: String, subject: String, grade: String) = """
        {"PSACert":{"CertNumber":"12345678","SpecID":1,"SpecNumber":"x","LabelType":"LighthouseLabel","ReverseBarCode":false,
        "Year":"1999","Brand":"$brand","Category":"$category","CardNumber":"4","Subject":"$subject","Variety":"HOLO",
        "IsPSADNA":false,"IsDualCert":false,"GradeDescription":"$grade","CardGrade":"$grade","TotalPopulation":120,
        "TotalPopulationWithQualifier":0,"PopulationHigher":3,"ItemStatus":null},"DNACert":null}
    """.trimIndent()

    @Test fun pokemonSlab() {
        val c = PsaClient.parse(cert("POKEMON GAME", "TCG CARDS", "CHARIZARD-HOLO", "GEM MT 10"))!!
        assertEquals(CardGame.POKEMON, c.game)
        assertEquals("10", c.grade)
        val card = c.toCard()
        assertEquals("Charizard-holo", card.name)
        assertEquals(Grader.PSA, card.grader)
        assertEquals("12345678", card.certNumber)
        assertEquals("1999", card.year)
        assertEquals("4", card.number)
        assertTrue(card.notes.contains("pop 120"))
    }

    @Test fun sportsAndHalfGrades() {
        val c = PsaClient.parse(cert("TOPPS UPDATE", "BASEBALL CARDS", "MIKE TROUT", "NM-MT 8.5"))!!
        assertEquals(CardGame.SPORTS, c.game)
        assertEquals("8.5", c.grade)
        assertEquals("Mike Trout", c.toCard().subject)
    }

    @Test fun otherGamesAndAuthentic() {
        assertEquals(CardGame.YUGIOH, PsaClient.parse(cert("YU-GI-OH! LOB", "TCG CARDS", "DARK MAGICIAN", "MINT 9"))!!.game)
        assertEquals(CardGame.OTHER, PsaClient.parse(cert("GARBAGE PAIL KIDS", "NON-SPORT CARDS", "ADAM BOMB", "AUTHENTIC"))!!.game)
        assertEquals("Authentic", PsaClient.parse(cert("X", "NON-SPORT CARDS", "Y", "AUTHENTIC"))!!.grade)
    }

    @Test fun notFound() {
        assertNull(PsaClient.parse("""{"IsValidRequest":true,"ServerMessage":"No data found"}"""))
        assertNull(PsaClient.cleanCert("12a"))
        assertEquals("12345678", PsaClient.cleanCert(" 1234 5678 "))
    }

    @Test fun images() {
        val list = """[{"IsFrontImage":false,"ImageURL":"https://img/back.jpg"},{"IsFrontImage":true,"ImageURL":"https://img/front.jpg"}]"""
        assertEquals("https://img/front.jpg", PsaClient.parseImage(list))
        assertEquals("https://img/a.jpg", PsaClient.parseImage("""{"Url":"https://img/a.jpg"}"""))
        assertNull(PsaClient.parseImage("[]"))
    }
}
