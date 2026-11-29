package com.splashmobileproductions.scorekeep.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A player or team taking part in a game, identified by seat order. */
data class Participant(
    val seat: Int,
    val name: String,
    val colorIndex: Int,
    /** For teams: the people on the team. */
    val members: List<String> = emptyList(),
) {
    /** "Us (Alice & Bob)" for teams with members, otherwise just the name. */
    val fullName: String get() = if (members.isEmpty()) name else "$name (${members.joinToString(" & ")})"
}

/**
 * One recorded score. [round] is the round number (1-based) or, in counter mode, the period.
 * For bid & tricks games [bid] is set first and [tricks] when the hand is finished.
 */
data class ScoreEntry(
    val id: Long = 0,
    val seat: Int,
    val round: Int,
    val points: Int,
    val bid: Int? = null,
    val tricks: Int? = null,
    val note: String = "",
    /** A team member bid nil alongside the team's bid. */
    val nilBid: Boolean = false,
    /** Whether that partner's nil succeeded; null until the hand is scored. */
    val nilMade: Boolean? = null,
)

data class RoundCell(
    val points: Int,
    val bid: Int?,
    val tricks: Int?,
    val note: String,
    val nilBid: Boolean = false,
    val nilMade: Boolean? = null,
)

data class RoundRow(
    val round: Int,
    val label: String,
    val detail: String?,
    val cells: Map<Int, RoundCell>,
    val complete: Boolean,
)

data class GameStatus(
    /** Total per seat, in seat order. */
    val totals: Map<Int, Int>,
    /** 1-based place per seat; ties share a place. */
    val places: Map<Int, Int>,
    val roundsPlayed: Int,
    /** The round being played now (1-based). */
    val currentRound: Int,
    val totalRounds: Int?,
    val isOver: Boolean,
    val winners: Set<Int>,
    val losers: Set<Int>,
    val leaders: Set<Int>,
)

object Scoring {

    // ---- Bid & tricks ----------------------------------------------------------------------

    /** Largest hand that can be dealt for [players] under [rules]. */
    fun maxHand(rules: BidRules, players: Int): Int =
        min(rules.maxHandSize, rules.deckSize / max(players, 1)).coerceAtLeast(1)

    /** Number of rounds a bid & tricks game lasts, or null for open-ended. */
    fun sequenceLength(rules: BidRules): Int? {
        val m = rules.maxHandSize
        return when (rules.handSequence) {
            HandSequence.UP_AND_DOWN, HandSequence.DOWN_AND_UP -> 2 * m - 1
            HandSequence.UP, HandSequence.DOWN -> m
            HandSequence.FIXED -> null
        }
    }

    /** Cards dealt in [round] (1-based). */
    fun handSize(rules: BidRules, round: Int): Int {
        val m = rules.maxHandSize
        val size = when (rules.handSequence) {
            HandSequence.UP -> round
            HandSequence.DOWN -> m - round + 1
            HandSequence.UP_AND_DOWN -> if (round <= m) round else 2 * m - round
            HandSequence.DOWN_AND_UP -> if (round <= m) m - round + 1 else round - m + 1
            HandSequence.FIXED -> m
        }
        return size.coerceIn(1, m)
    }

    data class BidResult(val points: Int, val made: Boolean, val bags: Int, val bagPenalty: Int)

    /** True when a bid of zero is played as a nil under [rules]. */
    fun isNil(rules: BidRules, bid: Int): Boolean = rules.nilBonus > 0 && bid == 0

    /**
     * Points for one bid. [priorBags] is the bags this seat had accumulated before this hand,
     * used to apply the sandbag penalty when the running count crosses the limit.
     *
     * A bid of zero is a nil when [BidRules.nilBonus] is set: it scores the bonus if no tricks
     * were taken and loses it otherwise, and tricks taken on a failed nil count as bags.
     * [partnerNil] adds a team partner's separate nil (true made, false failed) on top.
     */
    fun scoreBid(rules: BidRules, bid: Int, tricks: Int, priorBags: Int = 0, partnerNil: Boolean? = null): BidResult {
        val base = if (isNil(rules, bid)) {
            val made = tricks == 0
            val bags = if (rules.sandbagLimit > 0) tricks else 0
            BidResult(if (made) rules.nilBonus else -rules.nilBonus, made, bags, bagPenalty = 0)
        } else {
            val made = if (rules.exactRequired) tricks == bid else tricks >= bid
            if (made) {
                val over = tricks - bid
                val points = bid * rules.pointsPerBidTrick + rules.madeBonus + over * rules.overtrickPoints
                BidResult(points, made = true, bags = if (rules.sandbagLimit > 0) over else 0, bagPenalty = 0)
            } else {
                val penalty = bid * rules.missPenaltyPerBidTrick + abs(tricks - bid) * rules.missPenaltyPerTrickOff
                BidResult(-penalty, made = false, bags = 0, bagPenalty = 0)
            }
        }
        val nilPoints = when (partnerNil) {
            null -> 0
            true -> rules.nilBonus
            false -> -rules.nilBonus
        }
        var bagPenalty = 0
        if (base.bags > 0 && rules.sandbagLimit > 0) {
            val crossed = (priorBags + base.bags) / rules.sandbagLimit - priorBags / rules.sandbagLimit
            bagPenalty = crossed * rules.sandbagPenalty
        }
        return base.copy(points = base.points + nilPoints - bagPenalty, bagPenalty = bagPenalty)
    }

    private fun partnerNil(e: ScoreEntry): Boolean? = if (e.nilBid) e.nilMade ?: true else null

    /**
     * Recalculates points for every completed bid & tricks entry in round order so that edits
     * to earlier hands carry through (sandbags depend on history).
     */
    fun recomputeBidEntries(rules: BidRules, entries: List<ScoreEntry>): List<ScoreEntry> {
        val bags = mutableMapOf<Int, Int>()
        return entries.sortedWith(compareBy({ it.round }, { it.seat })).map { e ->
            val bid = e.bid
            val tricks = e.tricks
            if (bid == null || tricks == null) {
                e.copy(points = 0, note = "")
            } else {
                val prior = bags[e.seat] ?: 0
                val r = scoreBid(rules, bid, tricks, prior, partnerNil(e))
                bags[e.seat] = prior + r.bags
                e.copy(points = r.points, note = if (r.bagPenalty > 0) "Bag penalty -${r.bagPenalty}" else "")
            }
        }
    }

    /** Bags (overtricks) each seat had accumulated before [round]. */
    fun bagsBefore(rules: BidRules, entries: List<ScoreEntry>, round: Int): Map<Int, Int> {
        if (rules.sandbagLimit <= 0) return emptyMap()
        return entries
            .filter { it.round < round && it.bid != null && it.tricks != null }
            .groupBy { it.seat }
            .mapValues { (_, list) -> list.sumOf { scoreBid(rules, it.bid!!, it.tricks!!, partnerNil = partnerNil(it)).bags } }
    }

    // ---- Five Hundred ----------------------------------------------------------------------

    enum class Suit500(val symbol: String, val base: Int) {
        SPADES("♠", 40),
        CLUBS("♣", 60),
        DIAMONDS("♦", 80),
        HEARTS("♥", 100),
        NO_TRUMP("NT", 120),
        MISERE("Misère", 250),
        OPEN_MISERE("Open Misère", 500);

        val isMisere: Boolean get() = this == MISERE || this == OPEN_MISERE
    }

    data class Contract500(val tricks: Int, val suit: Suit500) {
        val value: Int get() = if (suit.isMisere) suit.base else (tricks - 6) * 100 + suit.base
        val label: String get() = if (suit.isMisere) suit.symbol else "$tricks${suit.symbol}"
    }

    /** Points for the bidding side. Misère must take zero tricks; a slam is worth at least 250. */
    fun score500Bidder(contract: Contract500, tricksWon: Int): Int {
        val made = if (contract.suit.isMisere) tricksWon == 0 else tricksWon >= contract.tricks
        if (!made) return -contract.value
        if (!contract.suit.isMisere && tricksWon == 10 && contract.value < 250) return 250
        return contract.value
    }

    fun score500Defender(tricksWon: Int): Int = tricksWon * 10

    // ---- Game status -----------------------------------------------------------------------

    fun totalRounds(profile: GameProfile): Int? =
        profile.maxRounds ?: profile.bidRules?.takeIf { profile.usesBidRules }?.let { sequenceLength(it) }

    fun completedRounds(profile: GameProfile, seats: List<Int>, entries: List<ScoreEntry>): Set<Int> {
        if (profile.mode == ScoringMode.COUNTER) return emptySet()
        return entries.groupBy { it.round }.filter { (_, list) ->
            if (profile.mode == ScoringMode.BID_TRICKS) {
                seats.all { s -> list.any { it.seat == s && it.tricks != null } }
            } else {
                list.isNotEmpty()
            }
        }.keys
    }

    fun totals(profile: GameProfile, seats: List<Int>, entries: List<ScoreEntry>): Map<Int, Int> {
        val sums = entries.groupBy { it.seat }.mapValues { (_, l) -> l.sumOf { it.points } }
        return seats.associateWith { s ->
            val sum = sums[s] ?: 0
            if (profile.countDown) profile.startingScore - sum else profile.startingScore + sum
        }
    }

    fun status(
        profile: GameProfile,
        seats: List<Int>,
        entries: List<ScoreEntry>,
        manuallyEnded: Boolean = false,
    ): GameStatus {
        val totals = totals(profile, seats, entries)
        val completed = completedRounds(profile, seats, entries)
        val roundsPlayed = completed.size
        val currentRound = (completed.maxOrNull() ?: 0) + 1
        val totalRounds = totalRounds(profile)

        val lowWins = profile.winCondition == WinCondition.LOWEST && !profile.countDown
        fun best(candidates: Collection<Int>): Set<Int> {
            if (candidates.isEmpty()) return emptySet()
            val values = candidates.map { totals.getValue(it) }
            val target = if (profile.countDown || lowWins) values.min() else values.max()
            return candidates.filter { totals.getValue(it) == target }.toSet()
        }

        var isOver = false
        var winners = emptySet<Int>()
        var losers = emptySet<Int>()

        if (profile.countDown) {
            val zero = seats.filter { totals.getValue(it) <= 0 }
            if (zero.isNotEmpty()) {
                isOver = true
                winners = zero.toSet()
            }
        } else {
            profile.loseScore?.let { lose ->
                val out = seats.filter { totals.getValue(it) <= lose }
                if (out.isNotEmpty()) {
                    isOver = true
                    losers = out.toSet()
                    winners = best(seats - losers)
                }
            }
            val target = profile.targetScore
            if (!isOver && target != null) {
                if (lowWins) {
                    if (seats.any { totals.getValue(it) >= target }) {
                        isOver = true
                        winners = best(seats)
                    }
                } else {
                    val ordered = seats.map { totals.getValue(it) }.sortedDescending()
                    val top = ordered.firstOrNull()
                    if (top != null && top >= target) {
                        val second = ordered.getOrNull(1)
                        if (second == null || top - second >= max(profile.winBy, 1)) {
                            isOver = true
                            winners = best(seats)
                        }
                    }
                }
            }
        }
        if (!isOver && totalRounds != null && roundsPlayed >= totalRounds) {
            isOver = true
            winners = best(seats)
        }
        if (!isOver && manuallyEnded) {
            isOver = true
            winners = best(seats)
        }

        // Pending bids (no tricks yet) don't count as scoring.
        val anyScored = entries.any { it.bid == null || it.tricks != null }
        val leaders = if (anyScored) best(seats) else emptySet()
        val order = seats.sortedWith(
            if (profile.countDown || lowWins) compareBy { totals.getValue(it) }
            else compareByDescending { totals.getValue(it) }
        )
        val places = mutableMapOf<Int, Int>()
        order.forEachIndexed { index, seat ->
            val prev = order.getOrNull(index - 1)
            places[seat] = if (prev != null && totals[prev] == totals[seat]) places.getValue(prev) else index + 1
        }

        return GameStatus(
            totals = totals,
            places = places,
            roundsPlayed = roundsPlayed,
            currentRound = currentRound,
            totalRounds = totalRounds,
            isOver = isOver,
            winners = winners,
            losers = losers,
            leaders = leaders,
        )
    }

    /** Seat that deals [round], rotating from [firstDealer]. */
    fun dealerFor(round: Int, seatCount: Int, firstDealer: Int = 0): Int =
        if (seatCount == 0) 0 else (firstDealer + round - 1).mod(seatCount)

    fun roundLabel(profile: GameProfile, round: Int): String = when {
        profile.mode == ScoringMode.COUNTER && profile.periodName != null ->
            if (profile.periodCount in 1..<round) "OT${if (round - profile.periodCount > 1) round - profile.periodCount else ""}"
            else "${profile.periodName.first()}$round"
        else -> round.toString()
    }

    fun periodName(profile: GameProfile, period: Int): String {
        val name = profile.periodName ?: return ""
        return if (profile.periodCount in 1..<period) {
            val ot = period - profile.periodCount
            if (ot == 1) "Overtime" else "Overtime $ot"
        } else {
            "$name $period"
        }
    }

    /** Rows for the score table, one per round (or period in counter mode). */
    fun roundRows(profile: GameProfile, seats: List<Int>, entries: List<ScoreEntry>): List<RoundRow> {
        val completed = completedRounds(profile, seats, entries)
        return entries.groupBy { it.round }.toSortedMap().map { (round, list) ->
            val cells = list.groupBy { it.seat }.mapValues { (_, l) ->
                RoundCell(
                    points = l.sumOf { it.points },
                    bid = l.firstNotNullOfOrNull { it.bid },
                    tricks = l.firstNotNullOfOrNull { it.tricks },
                    note = l.map { it.note }.filter { it.isNotBlank() }.joinToString(" · "),
                    nilBid = l.any { it.nilBid },
                    nilMade = l.firstNotNullOfOrNull { it.nilMade },
                )
            }
            val detail = profile.bidRules?.takeIf { profile.usesBidRules }?.let {
                val n = handSize(it, round)
                if (n == 1) "1 card" else "$n cards"
            }
            RoundRow(
                round = round,
                label = roundLabel(profile, round),
                detail = detail,
                cells = cells,
                complete = profile.mode == ScoringMode.COUNTER || round in completed,
            )
        }
    }

    /**
     * Applies the countdown bust rule: if a turn would take a seat below zero it scores nothing.
     * [currentTotal] is the seat's total before the turn.
     */
    fun applyBust(profile: GameProfile, currentTotal: Int, points: Int): Pair<Int, Boolean> {
        if (!profile.countDown || !profile.bustBelowZero) return points to false
        return if (currentTotal - points < 0) 0 to true else points to false
    }
}
