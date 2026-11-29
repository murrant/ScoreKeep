package com.splashmobileproductions.scorekeep.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringTest {

    private fun entries(vararg rounds: List<Int>): List<ScoreEntry> =
        rounds.flatMapIndexed { r, points -> points.mapIndexed { seat, p -> ScoreEntry(seat = seat, round = r + 1, points = p) } }

    @Test
    fun fiveHundredContractValues() {
        assertEquals(40, Scoring.Contract500(6, Scoring.Suit500.SPADES).value)
        assertEquals(300, Scoring.Contract500(8, Scoring.Suit500.HEARTS).value)
        assertEquals(520, Scoring.Contract500(10, Scoring.Suit500.NO_TRUMP).value)
        assertEquals(250, Scoring.Contract500(6, Scoring.Suit500.MISERE).value)
        assertEquals(500, Scoring.Contract500(6, Scoring.Suit500.OPEN_MISERE).value)
    }

    @Test
    fun fiveHundredScoring() {
        val eightHearts = Scoring.Contract500(8, Scoring.Suit500.HEARTS)
        assertEquals(300, Scoring.score500Bidder(eightHearts, 8))
        assertEquals(-300, Scoring.score500Bidder(eightHearts, 7))
        // Slam on a cheap contract is worth 250.
        assertEquals(250, Scoring.score500Bidder(Scoring.Contract500(7, Scoring.Suit500.SPADES), 10))
        assertEquals(250, Scoring.score500Bidder(Scoring.Contract500(6, Scoring.Suit500.MISERE), 0))
        assertEquals(-250, Scoring.score500Bidder(Scoring.Contract500(6, Scoring.Suit500.MISERE), 1))
        assertEquals(30, Scoring.score500Defender(3))
    }

    @Test
    fun riverBidScoring() {
        val rules = BuiltInProfiles.upAndDownTheRiver.bidRules!!
        assertEquals(13, Scoring.scoreBid(rules, 3, 3).points)
        assertEquals(10, Scoring.scoreBid(rules, 0, 0).points)
        assertEquals(0, Scoring.scoreBid(rules, 2, 3).points)
        assertFalse(Scoring.scoreBid(rules, 2, 1).made)
    }

    @Test
    fun spadesBidScoringWithBags() {
        val rules = BuiltInProfiles.spades.bidRules!!
        assertEquals(42, Scoring.scoreBid(rules, 4, 6).points)
        assertEquals(-40, Scoring.scoreBid(rules, 4, 3).points)
        // 9 prior bags + 2 more crosses 10: -100.
        val r = Scoring.scoreBid(rules, 4, 6, priorBags = 9)
        assertEquals(42 - 100, r.points)
        assertEquals(100, r.bagPenalty)
    }

    @Test
    fun recomputeAppliesBagsAcrossRounds() {
        val rules = BuiltInProfiles.spades.bidRules!!
        val list = (1..3).map { round -> ScoreEntry(id = round.toLong(), seat = 0, round = round, points = 0, bid = 3, tricks = 7) }
        val result = Scoring.recomputeBidEntries(rules, list)
        assertEquals(listOf(34, 34, 34 - 100), result.map { it.points })
    }

    @Test
    fun riverHandSequence() {
        val rules = BidRules(handSequence = HandSequence.UP_AND_DOWN, maxHandSize = 3)
        assertEquals(listOf(1, 2, 3, 2, 1), (1..5).map { Scoring.handSize(rules, it) })
        assertEquals(5, Scoring.sequenceLength(rules))
        assertEquals(7, Scoring.maxHand(BidRules(maxHandSize = 10), 7))
    }

    @Test
    fun heartsEndsAtTargetAndLowestWins() {
        val p = BuiltInProfiles.hearts
        val seats = listOf(0, 1, 2)
        val notOver = Scoring.status(p, seats, entries(listOf(10, 16, 0), listOf(26, 0, 0)))
        assertFalse(notOver.isOver)
        assertEquals(setOf(2), notOver.leaders)
        val over = Scoring.status(p, seats, entries(listOf(90, 16, 0), listOf(13, 13, 0)))
        assertTrue(over.isOver)
        assertEquals(setOf(2), over.winners)
        assertEquals(1, over.places[2])
    }

    @Test
    fun winByTwo() {
        val p = BuiltInProfiles.tableTennis
        val counter = { a: Int, b: Int ->
            List(a) { ScoreEntry(seat = 0, round = 1, points = 1) } + List(b) { ScoreEntry(seat = 1, round = 1, points = 1) }
        }
        assertFalse(Scoring.status(p, listOf(0, 1), counter(11, 10)).isOver)
        val s = Scoring.status(p, listOf(0, 1), counter(13, 11))
        assertTrue(s.isOver)
        assertEquals(setOf(0), s.winners)
    }

    @Test
    fun fiveHundredLoseScore() {
        val s = Scoring.status(BuiltInProfiles.fiveHundred, listOf(0, 1), entries(listOf(-520, 60)))
        assertTrue(s.isOver)
        assertEquals(setOf(0), s.losers)
        assertEquals(setOf(1), s.winners)
    }

    @Test
    fun dartsCountdownAndBust() {
        val p = BuiltInProfiles.darts
        assertEquals(0 to true, Scoring.applyBust(p, 40, 60))
        assertEquals(40 to false, Scoring.applyBust(p, 40, 40))
        val s = Scoring.status(p, listOf(0, 1), entries(listOf(501, 100)))
        assertTrue(s.isOver)
        assertEquals(setOf(0), s.winners)
        assertEquals(401, s.totals[1])
    }

    @Test
    fun golfEndsAfterNineHoles() {
        val p = BuiltInProfiles.golf
        val holes = List(9) { listOf(4, 5) }.toTypedArray()
        val s = Scoring.status(p, listOf(0, 1), entries(*holes))
        assertTrue(s.isOver)
        assertEquals(setOf(0), s.winners)
    }

    @Test
    fun bidRoundIncompleteUntilTricksEntered() {
        val p = BuiltInProfiles.upAndDownTheRiver
        val pending = listOf(ScoreEntry(seat = 0, round = 1, points = 0, bid = 1), ScoreEntry(seat = 1, round = 1, points = 0, bid = 0))
        val s = Scoring.status(p, listOf(0, 1), pending)
        assertEquals(0, s.roundsPlayed)
        assertEquals(1, s.currentRound)
    }

    @Test
    fun expressions() {
        assertEquals(30, Expression.evaluate("15+10+5"))
        assertEquals(-15, Expression.evaluate("-3*5"))
        assertEquals(7, Expression.evaluate("(1+2)*2+1"))
        assertNull(Expression.evaluate("5+"))
        assertNull(Expression.evaluate(""))
    }

    @Test
    fun nilBids() {
        val rules = BuiltInProfiles.spades.bidRules!!
        assertEquals(100, Scoring.scoreBid(rules, 0, 0).points)
        assertEquals(-100, Scoring.scoreBid(rules, 0, 2).points)
        assertEquals(2, Scoring.scoreBid(rules, 0, 2).bags)
        // Team bid 4 made with one overtrick, plus partner nil made / set.
        assertEquals(41 + 100, Scoring.scoreBid(rules, 4, 5, partnerNil = true).points)
        assertEquals(41 - 100, Scoring.scoreBid(rules, 4, 5, partnerNil = false).points)
        // Without nil rules a zero bid is an ordinary bid.
        assertEquals(10, Scoring.scoreBid(BuiltInProfiles.upAndDownTheRiver.bidRules!!, 0, 0).points)
    }

    @Test
    fun partnerNilCarriesThroughRecompute() {
        val rules = BuiltInProfiles.spades.bidRules!!
        val e = ScoreEntry(id = 1, seat = 0, round = 1, points = 0, bid = 3, tricks = 3, nilBid = true, nilMade = false)
        assertEquals(30 - 100, Scoring.recomputeBidEntries(rules, listOf(e)).single().points)
    }

    @Test
    fun dealerRotatesFromChosenSeat() {
        assertEquals(listOf(0, 1, 2, 0), (1..4).map { Scoring.dealerFor(it, 3) })
        assertEquals(listOf(2, 0, 1, 2), (1..4).map { Scoring.dealerFor(it, 3, firstDealer = 2) })
    }

    @Test
    fun builtInProfileIdsAreUnique() {
        assertEquals(BuiltInProfiles.all.size, BuiltInProfiles.all.map { it.id }.toSet().size)
    }
}
