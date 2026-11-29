package com.splashmobileproductions.scorekeep.model

object BuiltInProfiles {

    val scoreSheet = GameProfile(
        id = "builtin.scoresheet",
        name = "Score Sheet",
        emoji = "📝",
        description = "A blank score sheet. Add everyone's points each round.",
        builtIn = true,
        mode = ScoringMode.ROUNDS,
    )

    val counter = GameProfile(
        id = "builtin.counter",
        name = "Tally Counter",
        emoji = "🔢",
        description = "Tap to count. Works for almost anything.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        quickActions = listOf(QuickAction("+1", 1), QuickAction("+5", 5), QuickAction("+10", 10)),
    )

    val fiveHundred = GameProfile(
        id = "builtin.500",
        name = "500",
        emoji = "🃏",
        description = "Contract scoring on the Avondale schedule. First to 500 wins, -500 loses.",
        builtIn = true,
        mode = ScoringMode.FIVE_HUNDRED,
        participantLabel = "Team",
        defaultParticipants = listOf("Us", "Them"),
        minParticipants = 2,
        maxParticipants = 3,
        targetScore = 500,
        loseScore = -500,
        roundName = "Hand",
        trackDealer = true,
    )

    val hearts = GameProfile(
        id = "builtin.hearts",
        name = "Hearts",
        emoji = "♥️",
        description = "26 points a hand. Game ends at 100 and lowest score wins.",
        builtIn = true,
        mode = ScoringMode.ROUNDS,
        minParticipants = 3,
        maxParticipants = 6,
        winCondition = WinCondition.LOWEST,
        targetScore = 100,
        roundName = "Hand",
        roundTotal = 26,
        shootTheMoon = true,
        trackDealer = true,
        quickValues = listOf(0, 1, 13),
    )

    val upAndDownTheRiver = GameProfile(
        id = "builtin.river",
        name = "Up and Down the River",
        emoji = "🌊",
        description = "Bid exactly to score 10 + your bid. Hands grow to the max, then back down.",
        builtIn = true,
        mode = ScoringMode.BID_TRICKS,
        minParticipants = 2,
        maxParticipants = 10,
        roundName = "Hand",
        trackDealer = true,
        bidRules = BidRules(
            pointsPerBidTrick = 1,
            madeBonus = 10,
            exactRequired = true,
            handSequence = HandSequence.UP_AND_DOWN,
            maxHandSize = 7,
        ),
    )

    val euchre = GameProfile(
        id = "builtin.euchre",
        name = "Euchre",
        emoji = "♣️",
        description = "Two teams race to 10. Tap a point, march, or loner.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        participantLabel = "Team",
        defaultParticipants = listOf("Us", "Them"),
        minParticipants = 2,
        maxParticipants = 2,
        targetScore = 10,
        roundName = "Hand",
        quickActions = listOf(
            QuickAction("Point", 1),
            QuickAction("March / Euchre", 2),
            QuickAction("Loner", 4),
        ),
    )

    val spades = GameProfile(
        id = "builtin.spades",
        name = "Spades",
        emoji = "♠️",
        description = "10 per trick bid, 1 per bag, nil is worth 100. 10 bags costs 100. First to 500.",
        builtIn = true,
        mode = ScoringMode.BID_TRICKS,
        participantLabel = "Team",
        defaultParticipants = listOf("Us", "Them"),
        minParticipants = 2,
        maxParticipants = 4,
        targetScore = 500,
        loseScore = -200,
        roundName = "Hand",
        trackDealer = true,
        bidRules = BidRules(
            pointsPerBidTrick = 10,
            madeBonus = 0,
            overtrickPoints = 1,
            exactRequired = false,
            missPenaltyPerBidTrick = 10,
            sandbagLimit = 10,
            sandbagPenalty = 100,
            handSequence = HandSequence.FIXED,
            maxHandSize = 13,
            nilBonus = 100,
        ),
    )

    val cribbage = GameProfile(
        id = "builtin.cribbage",
        name = "Cribbage",
        emoji = "🪵",
        description = "Peg your way to 121.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        minParticipants = 2,
        maxParticipants = 4,
        targetScore = 121,
        roundName = "Hand",
        trackDealer = true,
        quickActions = listOf(
            QuickAction("+1", 1),
            QuickAction("+2", 2),
            QuickAction("+3", 3),
            QuickAction("+4", 4),
            QuickAction("+6", 6),
            QuickAction("+8", 8),
        ),
    )

    val rummy = GameProfile(
        id = "builtin.rummy",
        name = "Rummy",
        emoji = "🀄",
        description = "Add up melds each hand. First to 500 wins.",
        builtIn = true,
        mode = ScoringMode.ROUNDS,
        minParticipants = 2,
        maxParticipants = 8,
        targetScore = 500,
        roundName = "Hand",
        trackDealer = true,
    )

    val golf = GameProfile(
        id = "builtin.golf",
        name = "Golf",
        emoji = "⛳",
        description = "Cards or the course. Lowest total after 9 holes wins.",
        builtIn = true,
        mode = ScoringMode.ROUNDS,
        minParticipants = 1,
        maxParticipants = 8,
        winCondition = WinCondition.LOWEST,
        maxRounds = 9,
        roundName = "Hole",
        quickValues = listOf(2, 3, 4, 5, 6, 7),
    )

    val mexicanTrain = GameProfile(
        id = "builtin.mexicantrain",
        name = "Mexican Train",
        emoji = "🚂",
        description = "Count your pips each round. Lowest after 13 rounds wins.",
        builtIn = true,
        mode = ScoringMode.ROUNDS,
        minParticipants = 2,
        maxParticipants = 8,
        winCondition = WinCondition.LOWEST,
        maxRounds = 13,
    )

    val darts = GameProfile(
        id = "builtin.darts501",
        name = "Darts 501",
        emoji = "🎯",
        description = "Count down from 501. Hit exactly zero to win. Going under is a bust.",
        builtIn = true,
        mode = ScoringMode.ROUNDS,
        minParticipants = 1,
        maxParticipants = 8,
        startingScore = 501,
        countDown = true,
        bustBelowZero = true,
        roundName = "Turn",
        quickValues = listOf(26, 41, 45, 60, 81, 85, 100, 140, 180),
    )

    val basketball = GameProfile(
        id = "builtin.basketball",
        name = "Basketball",
        emoji = "🏀",
        description = "Free throws, buckets and threes, tracked by quarter.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        participantLabel = "Team",
        defaultParticipants = listOf("Home", "Away"),
        minParticipants = 2,
        maxParticipants = 2,
        quickActions = listOf(QuickAction("+1", 1), QuickAction("+2", 2), QuickAction("+3", 3)),
        periodName = "Quarter",
        periodCount = 4,
    )

    val football = GameProfile(
        id = "builtin.football",
        name = "Football",
        emoji = "🏈",
        description = "Touchdowns, kicks and safeties, tracked by quarter.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        participantLabel = "Team",
        defaultParticipants = listOf("Home", "Away"),
        minParticipants = 2,
        maxParticipants = 2,
        quickActions = listOf(
            QuickAction("TD", 6),
            QuickAction("PAT", 1),
            QuickAction("2PT", 2),
            QuickAction("FG", 3),
            QuickAction("Safety", 2),
        ),
        periodName = "Quarter",
        periodCount = 4,
    )

    val soccer = GameProfile(
        id = "builtin.soccer",
        name = "Soccer",
        emoji = "⚽",
        description = "Goals by half.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        participantLabel = "Team",
        defaultParticipants = listOf("Home", "Away"),
        minParticipants = 2,
        maxParticipants = 2,
        quickActions = listOf(QuickAction("Goal", 1)),
        periodName = "Half",
        periodCount = 2,
    )

    val volleyball = GameProfile(
        id = "builtin.volleyball",
        name = "Volleyball",
        emoji = "🏐",
        description = "Rally scoring to 25, win by 2.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        participantLabel = "Team",
        defaultParticipants = listOf("Home", "Away"),
        minParticipants = 2,
        maxParticipants = 2,
        targetScore = 25,
        winBy = 2,
        quickActions = listOf(QuickAction("Point", 1)),
    )

    val tableTennis = GameProfile(
        id = "builtin.tabletennis",
        name = "Table Tennis",
        emoji = "🏓",
        description = "First to 11, win by 2.",
        builtIn = true,
        mode = ScoringMode.COUNTER,
        minParticipants = 2,
        maxParticipants = 2,
        targetScore = 11,
        winBy = 2,
        quickActions = listOf(QuickAction("Point", 1)),
    )

    /** Display order on the profile picker. */
    val all: List<GameProfile> = listOf(
        scoreSheet,
        counter,
        fiveHundred,
        hearts,
        upAndDownTheRiver,
        euchre,
        spades,
        cribbage,
        rummy,
        golf,
        mexicanTrain,
        darts,
        basketball,
        football,
        soccer,
        volleyball,
        tableTennis,
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): GameProfile? = byId[id]
}
