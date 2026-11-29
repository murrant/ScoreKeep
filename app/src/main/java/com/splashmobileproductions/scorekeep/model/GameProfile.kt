package com.splashmobileproductions.scorekeep.model

import kotlinx.serialization.Serializable

/** How the scoring screen is laid out and how points are entered. */
@Serializable
enum class ScoringMode(val label: String, val description: String) {
    /** Big tap targets per player with quick +/- buttons. Sports, cribbage, euchre. */
    COUNTER("Counter", "Big tiles with quick-tap buttons. Great for sports and running tallies."),

    /** A score sheet: enter a number for every player each round. Hearts, rummy, golf. */
    ROUNDS("Score sheet", "Enter everyone's points at the end of each round."),

    /** Each round, players bid a number of tricks, then record tricks taken. */
    BID_TRICKS("Bid & tricks", "Record bids, then tricks taken. Points are calculated for you."),

    /** Five Hundred contract scoring (Avondale schedule). */
    FIVE_HUNDRED("500 contracts", "Pick the contract and tricks won. Points are calculated for you."),
}

@Serializable
enum class WinCondition(val label: String) {
    HIGHEST("Highest score wins"),
    LOWEST("Lowest score wins"),
}

/** A one-tap button that adds [points] to a player. */
@Serializable
data class QuickAction(val label: String, val points: Int)

/** Order of hand sizes across the rounds of a bid & tricks game. */
@Serializable
enum class HandSequence(val label: String) {
    UP_AND_DOWN("1 → max → 1"),
    DOWN_AND_UP("max → 1 → max"),
    UP("1 → max"),
    DOWN("max → 1"),
    FIXED("Same every round"),
}

/** Scoring rules for [ScoringMode.BID_TRICKS]. */
@Serializable
data class BidRules(
    /** Points for each trick bid, when the bid is made. */
    val pointsPerBidTrick: Int = 1,
    /** Flat bonus for making the bid. */
    val madeBonus: Int = 10,
    /** Points for each trick over the bid (only when [exactRequired] is false). */
    val overtrickPoints: Int = 0,
    /** When true, taking more tricks than bid counts as missing the bid. */
    val exactRequired: Boolean = true,
    /** Penalty per trick bid when the bid is missed. */
    val missPenaltyPerBidTrick: Int = 0,
    /** Penalty per trick the result was off by when the bid is missed. */
    val missPenaltyPerTrickOff: Int = 0,
    /** Number of overtricks ("bags") that trigger [sandbagPenalty]. 0 disables. */
    val sandbagLimit: Int = 0,
    val sandbagPenalty: Int = 0,
    val handSequence: HandSequence = HandSequence.UP_AND_DOWN,
    /** Largest hand dealt. Capped by deck size / players when a game starts. */
    val maxHandSize: Int = 7,
    val deckSize: Int = 52,
    /** When false, the dealer may not make bids add up to the number of tricks ("screw the dealer"). */
    val bidsMayEqualTricks: Boolean = true,
    /**
     * Bonus for a nil bid (taking no tricks), lost if the nil fails. 0 disables nil.
     * A player bidding 0 is a nil; a team can also mark one partner as bidding nil.
     */
    val nilBonus: Int = 0,
)

/**
 * A game profile configures the scoring screen: layout, quick buttons, targets and how
 * winners are decided. Built-in profiles ship with the app; users can create their own.
 *
 * A running game stores a snapshot of its profile so editing a profile never changes
 * a game already in progress.
 */
@Serializable
data class GameProfile(
    val id: String,
    val name: String,
    val emoji: String = "🎲",
    val description: String = "",
    val builtIn: Boolean = false,
    val mode: ScoringMode = ScoringMode.ROUNDS,
    /** What a participant is called: "Player", "Team", "Side". */
    val participantLabel: String = "Player",
    /** Names pre-filled when starting a game (e.g. "Home", "Away"). */
    val defaultParticipants: List<String> = emptyList(),
    val minParticipants: Int = 1,
    val maxParticipants: Int = 12,
    val winCondition: WinCondition = WinCondition.HIGHEST,
    val startingScore: Int = 0,
    /** Points are subtracted from [startingScore]; first to exactly zero wins (darts). */
    val countDown: Boolean = false,
    /** Going below zero is a bust and the turn scores nothing. Only with [countDown]. */
    val bustBelowZero: Boolean = false,
    /** Game ends once someone reaches this score. */
    val targetScore: Int? = null,
    /** Anyone at or below this score loses (500's -500). */
    val loseScore: Int? = null,
    /** Required lead over second place to win at the target (table tennis: 2). */
    val winBy: Int = 1,
    /** Game ends after this many rounds (golf: 9). */
    val maxRounds: Int? = null,
    /** Word for one round: "Round", "Hand", "Hole", "Turn". */
    val roundName: String = "Round",
    /** Counter mode: one-tap buttons. */
    val quickActions: List<QuickAction> = listOf(QuickAction("+1", 1)),
    /** Counter mode: name of a period ("Quarter", "Half"). Null hides period tracking. */
    val periodName: String? = null,
    val periodCount: Int = 0,
    /** Score sheet: the points in a round always add up to this (hearts: 26). Enables auto-fill. */
    val roundTotal: Int? = null,
    /** Score sheet: show a "shot the moon" button that gives everyone else [roundTotal]. */
    val shootTheMoon: Boolean = false,
    /** Score sheet: one-tap values shown above the keypad (darts 60, 100, 180…). */
    val quickValues: List<Int> = emptyList(),
    /** Show who deals each round. */
    val trackDealer: Boolean = false,
    val bidRules: BidRules? = null,
) {
    val usesBidRules: Boolean get() = mode == ScoringMode.BID_TRICKS

    /** Teams can list who is on them. */
    val isTeamGame: Boolean get() = participantLabel.equals("Team", ignoreCase = true)

    fun participantDefaults(count: Int): List<String> =
        List(count) { i -> defaultParticipants.getOrNull(i) ?: "$participantLabel ${i + 1}" }
}
