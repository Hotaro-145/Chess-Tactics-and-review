package com.chesspuzzles.trainer.data

data class Puzzle(
    val uid: Long,
    val lichessId: String,
    val fen: String,
    val moves: List<String>,
    val rating: Int,
    val popularity: Int,
    val themes: List<String>
)

enum class ThemeCategory(val title: String) {
    CHECKMATES("Checkmates & Mating Patterns"),
    TACTICS("Tactical Motifs"),
    PHASES_ENDGAMES("Game Phases & Endgames"),
    LENGTH_GOAL("Length, Goal & Master")
}

data class ThemeDefinition(
    val slug: String,
    val title: String,
    val description: String,
    val category: ThemeCategory
)

object ThemeCatalog {
    val allThemes: List<ThemeDefinition> = listOf(
        // Checkmates & Mating Patterns
        ThemeDefinition("mateIn1", "Mate in 1", "Deliver checkmate in one move.", ThemeCategory.CHECKMATES),
        ThemeDefinition("mateIn2", "Mate in 2", "Deliver checkmate in two moves.", ThemeCategory.CHECKMATES),
        ThemeDefinition("mateIn3", "Mate in 3", "Deliver checkmate in three moves.", ThemeCategory.CHECKMATES),
        ThemeDefinition("mateIn4", "Mate in 4", "Deliver checkmate in four moves.", ThemeCategory.CHECKMATES),
        ThemeDefinition("mateIn5", "Mate in 5+", "Calculate a deep mating sequence of five or more moves.", ThemeCategory.CHECKMATES),
        ThemeDefinition("mate", "All Checkmates", "Win the game directly by checkmating the king.", ThemeCategory.CHECKMATES),
        ThemeDefinition("backRankMate", "Back Rank Mate", "Trap and mate the king on its home rank behind its pawns.", ThemeCategory.CHECKMATES),
        ThemeDefinition("smotheredMate", "Smothered Mate", "Knight checkmate where the king is boxed in by its own pieces.", ThemeCategory.CHECKMATES),
        ThemeDefinition("arabianMate", "Arabian Mate", "Knight and rook coordinate to trap the king in a corner.", ThemeCategory.CHECKMATES),
        ThemeDefinition("anastasiaMate", "Anastasia's Mate", "Knight and rook or queen trap the king along the board edge.", ThemeCategory.CHECKMATES),
        ThemeDefinition("bodenMate", "Boden's Mate", "Two criss-crossing bishops deliver mate against an obstructed king.", ThemeCategory.CHECKMATES),
        ThemeDefinition("doubleBishopMate", "Double Bishop Mate", "Two bishops on adjacent diagonals trap and mate the king.", ThemeCategory.CHECKMATES),
        ThemeDefinition("hookMate", "Hook Mate", "Rook, knight, and pawn cooperate with an enemy pawn blocking escape.", ThemeCategory.CHECKMATES),
        ThemeDefinition("operaMate", "Opera Mate", "Rook delivers mate on the back rank supported by a bishop.", ThemeCategory.CHECKMATES),
        ThemeDefinition("vukovicMate", "Vuković Mate", "Supported rook mates while a knight guards the escape squares.", ThemeCategory.CHECKMATES),
        ThemeDefinition("dovetailMate", "Dovetail Mate", "Queen mates an adjacent king blocked by two friendly pieces.", ThemeCategory.CHECKMATES),
        ThemeDefinition("epauletteMate", "Epaulette Mate", "Two adjacent escape squares beside the king are occupied.", ThemeCategory.CHECKMATES),
        ThemeDefinition("swallowstailMate", "Swallow's Tail Mate", "Queen mates directly in front of a king blocked behind.", ThemeCategory.CHECKMATES),
        ThemeDefinition("cornerMate", "Corner Mate", "Confine the king to the corner and deliver mate with a knight.", ThemeCategory.CHECKMATES),
        ThemeDefinition("blindSwineMate", "Blind Swine Mate", "Two rooks team up to mate in a 2x2 corner zone.", ThemeCategory.CHECKMATES),
        ThemeDefinition("killBoxMate", "Kill Box Mate", "Rook next to the king supported by a queen cutting off escape.", ThemeCategory.CHECKMATES),
        ThemeDefinition("balestraMate", "Balestra Mate", "Bishop delivers mate while a queen covers the escape squares.", ThemeCategory.CHECKMATES),
        ThemeDefinition("pillsburysMate", "Pillsbury's Mate", "Rook mates along a file while a bishop confines the king.", ThemeCategory.CHECKMATES),
        ThemeDefinition("morphysMate", "Morphy's Mate", "Bishop delivers mate while a rook seals the escape file.", ThemeCategory.CHECKMATES),
        ThemeDefinition("triangleMate", "Triangle Mate", "Queen and rook form a triangle to force mate on the edge.", ThemeCategory.CHECKMATES),

        // Tactical Motifs
        ThemeDefinition("fork", "Fork", "Attack two or more opponent pieces simultaneously.", ThemeCategory.TACTICS),
        ThemeDefinition("pin", "Pin", "Freeze a piece that cannot move without exposing a higher-value target.", ThemeCategory.TACTICS),
        ThemeDefinition("skewer", "Skewer", "Attack a high-value piece so a piece behind it falls when it moves.", ThemeCategory.TACTICS),
        ThemeDefinition("attraction", "Attraction", "Lure an enemy piece onto a vulnerable square with a sacrifice or exchange.", ThemeCategory.TACTICS),
        ThemeDefinition("zugzwang", "Zugzwang", "Force the opponent into a position where every legal move worsens their game.", ThemeCategory.TACTICS),
        ThemeDefinition("deflection", "Deflection", "Distract a key defender away from its critical defensive duty.", ThemeCategory.TACTICS),
        ThemeDefinition("discoveredAttack", "Discovered Attack", "Move a blocking piece to unveil an attack from a piece behind it.", ThemeCategory.TACTICS),
        ThemeDefinition("discoveredCheck", "Discovered Check", "Unveil a check by moving a piece out of a line of attack.", ThemeCategory.TACTICS),
        ThemeDefinition("doubleCheck", "Double Check", "Deliver check with two pieces at once—only the king can move.", ThemeCategory.TACTICS),
        ThemeDefinition("interference", "Interference", "Place a piece between two enemy pieces to sever their coordination.", ThemeCategory.TACTICS),
        ThemeDefinition("intermezzo", "Intermezzo (Zwischenzug)", "Slip in an unexpected in-between threat before completing an exchange.", ThemeCategory.TACTICS),
        ThemeDefinition("clearance", "Clearance", "Vacate a square, file, or diagonal with tempo for a follow-up tactic.", ThemeCategory.TACTICS),
        ThemeDefinition("xRayAttack", "X-Ray Attack", "Attack or defend a key square through an opposing piece.", ThemeCategory.TACTICS),
        ThemeDefinition("capturingDefender", "Capture the Defender", "Eliminate the piece guarding a critical square or target.", ThemeCategory.TACTICS),
        ThemeDefinition("sacrifice", "Sacrifice", "Give up material temporarily for a decisive attack or checkmate.", ThemeCategory.TACTICS),
        ThemeDefinition("quietMove", "Quiet Move", "Play a non-checking, non-capturing move creating an unstoppable threat.", ThemeCategory.TACTICS),
        ThemeDefinition("trappedPiece", "Trapped Piece", "Win an enemy piece that has run out of safe squares.", ThemeCategory.TACTICS),
        ThemeDefinition("hangingPiece", "Hanging Piece", "Spot and capture an undefended or under-defended piece.", ThemeCategory.TACTICS),
        ThemeDefinition("advancedPawn", "Advanced Pawn", "Push a far-advanced pawn to create promotion threats.", ThemeCategory.TACTICS),
        ThemeDefinition("promotion", "Promotion", "Promote a pawn to win material or force checkmate.", ThemeCategory.TACTICS),
        ThemeDefinition("underPromotion", "Underpromotion", "Promote to a knight, bishop, or rook instead of a queen.", ThemeCategory.TACTICS),
        ThemeDefinition("enPassant", "En Passant", "Use the en passant rule to unlock a decisive tactic.", ThemeCategory.TACTICS),
        ThemeDefinition("castling", "Castling", "Castle to bring the rook into battle or shield the king tactically.", ThemeCategory.TACTICS),
        ThemeDefinition("collinearMove", "Collinear Move", "Slide along an open line between facing pieces without capturing.", ThemeCategory.TACTICS),

        // Game Phases & Endgames
        ThemeDefinition("opening", "Opening", "Tactics arising in the opening phase of the game.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("middlegame", "Middlegame", "Complex tactical battles in the middlegame.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("endgame", "All Endgames", "Precision calculation with reduced material.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("pawnEndgame", "Pawn Endgame", "King-and-pawn calculation: opposition, breakthroughs, and races.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("rookEndgame", "Rook Endgame", "Lucena, Philidor, cuts, and active rook tactics.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("bishopEndgame", "Bishop Endgame", "Same-color and opposite-color bishop endgame tactics.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("knightEndgame", "Knight Endgame", "Knight forks, outposts, and pawn races in the endgame.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("queenEndgame", "Queen Endgame", "Queen checks, skewers, and promotion races.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("queenRookEndgame", "Queen & Rook Endgame", "Heavy-piece endgame coordination and mating nets.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("kingsideAttack", "Kingside Attack", "Break open a castled kingside fortress.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("queensideAttack", "Queenside Attack", "Storm a king castled on the queenside.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("attackingF2F7", "Attacking f2 / f7", "Target the weakest square near the uncastled king.", ThemeCategory.PHASES_ENDGAMES),
        ThemeDefinition("exposedKing", "Exposed King", "Punish a king caught without pawn shelter.", ThemeCategory.PHASES_ENDGAMES),

        // Length, Goal & Master
        ThemeDefinition("oneMove", "One-Move Puzzles", "Find the single decisive move.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("short", "Short (2 Moves)", "Two-move tactical combinations.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("long", "Long (3 Moves)", "Three-move tactical calculations.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("veryLong", "Very Long (4+ Moves)", "Deep multi-move calculation endurance.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("crushing", "Crushing Advantage", "Spot a tactic winning 6+ pawns of advantage.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("advantage", "Decisive Advantage", "Win 2 to 6 pawns of clear advantage.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("equality", "Save the Game (Equality)", "Find the only move to escape a losing position and equalize.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("defensiveMove", "Defensive Only-Move", "Defend precisely against a dangerous opponent threat.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("master", "Master Games", "Tactics from games played by titled masters.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("masterVsMaster", "Master vs Master", "Tactics from clashes between two titled players.", ThemeCategory.LENGTH_GOAL),
        ThemeDefinition("superGM", "Super GM Games", "Tactics from world-elite grandmaster games.", ThemeCategory.LENGTH_GOAL)
    )

    private val bySlug = allThemes.associateBy { it.slug }

    fun find(slug: String): ThemeDefinition? = bySlug[slug]

    fun displayName(slug: String): String =
        bySlug[slug]?.title ?: slug.replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replaceFirstChar { it.uppercase() }
}
