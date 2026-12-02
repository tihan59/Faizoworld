package com.example.ui.components

import kotlin.random.Random

object ConnectFourLogic {
    const val ROWS = 6
    const val COLS = 7
    val EMPTY_BOARD = "_".repeat(ROWS * COLS)

    data class MoveOutcome(
        val board: String,
        val gameOUid: String,
        val nextTurn: String,
        val winner: String,
    )

    fun lowestAvailableRow(board: String, col: Int): Int {
        if (board.length != ROWS * COLS || col !in 0 until COLS) return -1
        for (row in (ROWS - 1) downTo 0) {
            if (board[row * COLS + col] == '_') return row
        }
        return -1
    }

    fun detectWinner(board: String): Pair<String, List<Int>?> {
        if (board.length != ROWS * COLS) return "" to null
        val directions = listOf(
            0 to 1,   // horizontal
            1 to 0,   // vertical
            1 to 1,   // diagonal down-right
            1 to -1,  // diagonal down-left
        )
        for (row in 0 until ROWS) {
            for (col in 0 until COLS) {
                val mark = board[row * COLS + col]
                if (mark != 'X' && mark != 'O') continue
                for ((dr, dc) in directions) {
                    val endR = row + dr * 3
                    val endC = col + dc * 3
                    if (endR !in 0 until ROWS || endC !in 0 until COLS) continue
                    val cells = (0..3).map { step -> (row + dr * step) * COLS + (col + dc * step) }
                    if (cells.all { board[it] == mark }) {
                        return mark.toString() to cells
                    }
                }
            }
        }
        return if (!board.contains('_')) "DRAW" to null else "" to null
    }

    fun canUserDropInCol(
        board: String,
        col: Int,
        gameTurn: String,
        gameXUid: String,
        gameOUid: String,
        currentUid: String,
    ): Boolean {
        if (lowestAvailableRow(board, col) < 0) return false
        return when (gameTurn) {
            "X" -> currentUid == gameXUid && currentUid.isNotBlank()
            "O" -> {
                if (currentUid.isBlank()) false
                else if (gameOUid.isBlank()) currentUid != gameXUid
                else currentUid == gameOUid
            }
            else -> false
        }
    }

    fun applyMove(
        board: String,
        col: Int,
        currentTurn: String,
        currentUid: String,
        gameXUid: String,
        gameOUid: String,
    ): MoveOutcome? {
        if (!canUserDropInCol(board, col, currentTurn, gameXUid, gameOUid, currentUid)) {
            return null
        }
        val targetRow = lowestAvailableRow(board, col)
        if (targetRow < 0) return null
        val chars = board.toCharArray()
        chars[targetRow * COLS + col] = if (currentTurn == "O") 'O' else 'X'
        val nextBoard = String(chars)
        val resolvedOUid = if (currentTurn == "O" && gameOUid.isBlank()) currentUid else gameOUid
        val (winner, _) = detectWinner(nextBoard)
        val nextTurn = when {
            winner.isNotEmpty() -> "DONE"
            currentTurn == "X" -> "O"
            else -> "X"
        }
        return MoveOutcome(
            board = nextBoard,
            gameOUid = resolvedOUid,
            nextTurn = nextTurn,
            winner = winner,
        )
    }
}

object RpsGameLogic {
    const val ROCK = "R"
    const val PAPER = "P"
    const val SCISSORS = "S"

    fun isValidPick(pick: String?): Boolean = pick == ROCK || pick == PAPER || pick == SCISSORS

    fun resolveOutcome(p1Uid: String, p1Pick: String, p2Uid: String, p2Pick: String): String? {
        if (!isValidPick(p1Pick) || !isValidPick(p2Pick)) return null
        if (p1Pick == p2Pick) return "DRAW"
        val p1Wins = (p1Pick == ROCK && p2Pick == SCISSORS) ||
            (p1Pick == PAPER && p2Pick == ROCK) ||
            (p1Pick == SCISSORS && p2Pick == PAPER)
        return if (p1Wins) p1Uid else p2Uid
    }

    fun emojiFor(pick: String?): String = when (pick) {
        ROCK -> "🪨"
        PAPER -> "📄"
        SCISSORS -> "✂️"
        else -> "❓"
    }
}

object TriviaQuizBank {
    data class TriviaQuestion(
        val questionEn: String,
        val questionBn: String,
        val optionsEn: List<String>,
        val optionsBn: List<String>,
        val correctIndex: Int,
    )

    val questions: List<TriviaQuestion> = listOf(
        TriviaQuestion(
            questionEn = "Which river flows right beside Dhaka city?",
            questionBn = "ঢাকা শহরের পাশ দিয়ে কোন নদী বয়ে গেছে?",
            optionsEn = listOf("Padma", "Buriganga", "Jamuna", "Surma"),
            optionsBn = listOf("পদ্মা", "বুড়িগঙ্গা", "যমুনা", "সুরমা"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "What is the national flower of Bangladesh?",
            questionBn = "বাংলাদেশের জাতীয় ফুল কোনটি?",
            optionsEn = listOf("Rose", "Water Lily (Shapla)", "Sunflower", "Lotus"),
            optionsBn = listOf("গোলাপ", "শাপলা", "সূর্যমুখী", "পদ্ম"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "What is the length of the main Padma Bridge?",
            questionBn = "মূল পদ্মা সেতুর দৈর্ঘ্য কত কিলোমিটার?",
            optionsEn = listOf("4.80 km", "5.50 km", "6.15 km", "7.40 km"),
            optionsBn = listOf("৪.৮০ কিমি", "৫.৫০ কিমি", "৬.১৫ কিমি", "৭.৪০ কিমি"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which mangrove forest is the largest in the world?",
            questionBn = "বিশ্বের সবচেয়ে বড় ম্যানগ্রোভ বন কোনটি?",
            optionsEn = listOf("Amazon", "Sundarbans", "Congo Basin", "Daintree"),
            optionsBn = listOf("আমাজন", "সুন্দরবন", "কঙ্গো বেসিন", "ডেইনট্রি"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Which city is known as the 'City of Tea Gardens' in Bangladesh?",
            questionBn = "বাংলাদেশের 'চায়ের দেশ' বা দুটি পাতা একটি কুঁড়ির শহর কোনটি?",
            optionsEn = listOf("Rajshahi", "Sylhet", "Khulna", "Rangpur"),
            optionsBn = listOf("রাজশাহী", "সিলেট", "খুলনা", "রংপুর"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Which planet is known as the Red Planet?",
            questionBn = "কোন গ্রহকে 'লাল গ্রহ' বলা হয়?",
            optionsEn = listOf("Venus", "Jupiter", "Mars", "Saturn"),
            optionsBn = listOf("শুক্র", "বৃহস্পতি", "মঙ্গল", "শনি"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "How many districts are there in Bangladesh?",
            questionBn = "বাংলাদেশে মোট কতটি জেলা আছে?",
            optionsEn = listOf("60", "62", "64", "68"),
            optionsBn = listOf("৬০টি", "৬২টি", "৬৪টি", "৬৮টি"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "What is the chemical formula of pure water?",
            questionBn = "বিশুদ্ধ পানির রাসায়নিক সংকেত কী?",
            optionsEn = listOf("CO2", "H2O", "O2", "NaCl"),
            optionsBn = listOf("CO2", "H2O", "O2", "NaCl"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Which ocean is the deepest and largest on Earth?",
            questionBn = "পৃথিবীর সবচেয়ে বড় ও গভীর মহাসাগর কোনটি?",
            optionsEn = listOf("Indian Ocean", "Atlantic Ocean", "Pacific Ocean", "Arctic Ocean"),
            optionsBn = listOf("ভারত মহাসাগর", "আটলান্টিক মহাসাগর", "প্রশান্ত মহাসাগর", "সুমেরু মহাসাগর"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which month hosts Pohela Boishakh in the Gregorian calendar?",
            questionBn = "ইংরেজি কোন মাসে পহেলা বৈশাখ পালিত হয়?",
            optionsEn = listOf("March", "April", "May", "June"),
            optionsBn = listOf("মার্চ", "এপ্রিল", "মে", "জুন"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "What is the fastest land animal on Earth?",
            questionBn = "স্থলভাগের সবচেয়ে দ্রুতগতির প্রাণী কোনটি?",
            optionsEn = listOf("Lion", "Gazelle", "Cheetah", "Leopard"),
            optionsBn = listOf("সিংহ", "হরিণ", "চিতা বাঘ", "লেপার্ড"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which instrument measures atmospheric pressure?",
            questionBn = "বায়ুর চাপ মাপার যন্ত্রের নাম কী?",
            optionsEn = listOf("Thermometer", "Barometer", "Hygrometer", "Anemometer"),
            optionsBn = listOf("থার্মোমিটার", "ব্যারোমিটার", "হাইগ্রোমিটার", "অ্যানিমোমিটার"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Cox's Bazar is famous worldwide for what record?",
            questionBn = "কক্সবাজার বিশ্বজুড়ে কোন রেকর্ডের জন্য বিখ্যাত?",
            optionsEn = listOf("Highest waterfall", "Longest natural sea beach", "Deepest lake", "Largest coral island"),
            optionsBn = listOf("উচ্চতম জলপ্রপাত", "দীর্ঘতম প্রাকৃতিক সমুদ্রসৈকত", "গভীরতম হ্রদ", "বৃহত্তম প্রবাল দ্বীপ"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Which gas do plants mainly absorb during photosynthesis?",
            questionBn = "সালোকসংশ্লেষণের সময় গাছপালা প্রধানত কোন গ্যাস গ্রহণ করে?",
            optionsEn = listOf("Nitrogen", "Oxygen", "Carbon Dioxide", "Helium"),
            optionsBn = listOf("নাইট্রোজেন", "অক্সিজেন", "কার্বন ডাই-অক্সাইড", "হিলিয়াম"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "How many players are on a cricket team on the field during play?",
            questionBn = "একটি ক্রিকেট দলের কতজন খেলোয়াড় মাঠে খেলেন?",
            optionsEn = listOf("9", "10", "11", "12"),
            optionsBn = listOf("৯ জন", "১০ জন", "১১ জন", "১২ জন"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which star is closest to planet Earth?",
            questionBn = "পৃথিবীর সবচেয়ে কাছের নক্ষত্র কোনটি?",
            optionsEn = listOf("Sirius", "Proxima Centauri", "The Sun", "Polaris"),
            optionsBn = listOf("লুব্ধক", "প্রক্সিমা সেন্টোরাই", "সূর্য", "ধ্রুবতারা"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which fruit is the national fruit of Bangladesh?",
            questionBn = "বাংলাদেশের জাতীয় ফল কোনটি?",
            optionsEn = listOf("Mango", "Jackfruit", "Lychee", "Banana"),
            optionsBn = listOf("আম", "কাঁঠাল", "লিচু", "কলা"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "How many minutes does sunlight take to reach Earth?",
            questionBn = "সূর্য থেকে পৃথিবীতে আলো আসতে প্রায় কত সময় লাগে?",
            optionsEn = listOf("About 1 min", "About 8 min", "About 25 min", "About 1 hour"),
            optionsBn = listOf("প্রায় ১ মিনিট", "প্রায় ৮ মিনিট", "প্রায় ২৫ মিনিট", "প্রায় ১ ঘণ্টা"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Which district of Bangladesh is famous for Himsagar and Fazli mangoes?",
            questionBn = "বাংলাদেশের কোন অঞ্চল হিমসাগর ও ফজলি আমের জন্য বিখ্যাত?",
            optionsEn = listOf("Rajshahi", "Barishal", "Tangail", "Cumilla"),
            optionsBn = listOf("রাজশাহী", "বরিশাল", "টাঙ্গাইল", "কুমিল্লা"),
            correctIndex = 0,
        ),
        TriviaQuestion(
            questionEn = "In computing, 1 Kilobyte equals how many bytes?",
            questionBn = "কম্পিউটার বিজ্ঞানে ১ কিলোবাইট সমান সাধারণত কত বাইট ধরা হয়?",
            optionsEn = listOf("512", "1000", "1024", "2048"),
            optionsBn = listOf("৫১২", "১০০০", "১০২৪", "২০৪৮"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "What is the capital city of Japan?",
            questionBn = "জাপানের রাজধানীর নাম কী?",
            optionsEn = listOf("Kyoto", "Osaka", "Tokyo", "Yokohama"),
            optionsBn = listOf("কিয়োতো", "ওসাকা", "টোকিও", "ইয়োকোহামা"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which bird is the national bird of Bangladesh?",
            questionBn = "বাংলাদেশের জাতীয় পাখি কোনটি?",
            optionsEn = listOf("Kingfisher", "Magpie Robin (Doel)", "Sparrow", "Myna"),
            optionsBn = listOf("মাছরাঙা", "দোয়েল", "চড়ুই", "শালিক"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "At what temperature Celsius does pure water freeze at sea level?",
            questionBn = "স্বাভাবিক বায়ুচাপে কত ডিগ্রি সেলসিয়াস তাপমাত্রায় পানি বরফ হয়?",
            optionsEn = listOf("-10°C", "0°C", "4°C", "100°C"),
            optionsBn = listOf("-১০°C", "০°C", "৪°C", "১০০°C"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Which river is the longest river in the world (traditional measure)?",
            questionBn = "পৃথিবীর দীর্ঘতম নদী কোনটি হিসেবে পরিচিত?",
            optionsEn = listOf("Padma", "Mississippi", "Nile", "Danube"),
            optionsBn = listOf("পদ্মা", "মিসিসিপি", "নীল নদ", "দানিয়ুব"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which vitamin is produced in the skin from morning sunlight?",
            questionBn = "সকালের রোদ থেকে মানুষের ত্বকে কোন ভিটামিন তৈরি হয়?",
            optionsEn = listOf("Vitamin A", "Vitamin C", "Vitamin D", "Vitamin K"),
            optionsBn = listOf("ভিটামিন এ", "ভিটামিন সি", "ভিটামিন ডি", "ভিটামিন কে"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which mountain peak is the highest point in Bangladesh?",
            questionBn = "বাংলাদেশের সর্বোচ্চ পর্বতশৃঙ্গগুলোর অন্যতম কোনটি?",
            optionsEn = listOf("Saka Haphong / Keokradong", "Everest", "K2", "Kilimanjaro"),
            optionsBn = listOf("সাকা হাফং / কেওক্রাডং", "এভারেস্ট", "কে-টু", "কিলিমানজারো"),
            correctIndex = 0,
        ),
        TriviaQuestion(
            questionEn = "Which is the smallest continent by land area?",
            questionBn = "আয়তনে পৃথিবীর সবচেয়ে ছোট মহাদেশ কোনটি?",
            optionsEn = listOf("Europe", "Australia / Oceania", "Antarctica", "South America"),
            optionsBn = listOf("ইউরোপ", "অস্ট্রেলিয়া / ওশেনিয়া", "অ্যান্টার্কটিকা", "দক্ষিণ আমেরিকা"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "Who wrote the national anthem 'Amar Shonar Bangla'?",
            questionBn = "'আমার সোনার বাংলা' গানের রচয়িতা কে?",
            optionsEn = listOf("Kazi Nazrul Islam", "Rabindranath Tagore", "Jasimuddin", "Sukanta Bhattacharya"),
            optionsBn = listOf("কাজী নজরুল ইসলাম", "রবীন্দ্রনাথ ঠাকুর", "জসীমউদ্দীন", "সুকান্ত ভট্টাচার্য"),
            correctIndex = 1,
        ),
        TriviaQuestion(
            questionEn = "How many hearts does an octopus have?",
            questionBn = "একটি অক্টোপাসের শরীরে কতটি হৃৎপিণ্ড (heart) থাকে?",
            optionsEn = listOf("1", "2", "3", "4"),
            optionsBn = listOf("১টি", "২টি", "৩টি", "৪টি"),
            correctIndex = 2,
        ),
        TriviaQuestion(
            questionEn = "Which day is International Mother Language Day?",
            questionBn = "কোন দিনটি আন্তর্জাতিক মাতৃভাষা দিবস হিসেবে পালিত হয়?",
            optionsEn = listOf("16 December", "26 March", "21 February", "14 April"),
            optionsBn = listOf("১৬ ডিসেম্বর", "২৬ মার্চ", "২১ ফেব্রুয়ারি", "১৪ এপ্রিল"),
            correctIndex = 2,
        ),
    )

    fun pickRandomQuestion(excludeQuestion: String? = null): TriviaQuestion {
        val pool = if (excludeQuestion.isNullOrBlank() || questions.size <= 1) {
            questions
        } else {
            questions.filter { it.questionEn != excludeQuestion && it.questionBn != excludeQuestion }
                .ifEmpty { questions }
        }
        return pool[Random.nextInt(pool.size)]
    }
}
