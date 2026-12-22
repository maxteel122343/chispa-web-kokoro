package com.example.data.seed

import com.example.data.model.AssessmentQuestion
import com.example.data.model.CefrLevel
import com.example.data.model.GeneratedCardDraft
import com.example.data.model.PlanUnitTemplate
import com.example.data.model.StudySituation

object SeedCatalog {
    val SITUATIONS: List<StudySituation> = listOf(
        // daily_life (10)
        StudySituation("medical_appointment", "daily_life", "Booking a medical appointment", "Call a clinic to arrange a routine check-up.", "Receptionist offering times.", "Explain your reason and confirm an appointment."),
        StudySituation("neighbour_problem", "daily_life", "A problem with a neighbour", "Discuss repeated evening noise politely.", "Neighbour with their own routine.", "Explain the issue and agree on a compromise."),
        StudySituation("flat_viewing", "daily_life", "Viewing a flat", "Visit a flat you might rent.", "Estate agent answering questions.", "Ask about rent, conditions, and next steps."),
        StudySituation("school_meeting", "daily_life", "A school meeting", "Meet about a child's classroom progress.", "Teacher discussing progress.", "Explain a concern and agree on follow-up."),
        StudySituation("household_repair", "daily_life", "Arranging a household repair", "Arrange help for a broken appliance.", "Repair technician checking times.", "Describe the fault, timing, and cost."),
        StudySituation("recount_day", "daily_life", "Talking about your day", "Catch up with a friend at the end of the day.", "Friend listening and sharing.", "Describe what you did and react naturally."),
        StudySituation("weather_chat", "daily_life", "Talking about the weather", "Chat with a neighbour about today's weather.", "Friendly neighbour making small talk.", "Describe the weather and how it shifts your plans."),
        StudySituation("daily_routine", "daily_life", "Talking about your routine", "Talk about a normal weekday schedule.", "Acquaintance comparing routines.", "Describe usual times and activities."),
        StudySituation("household_chores", "daily_life", "Sharing household chores", "Divide chores with a housemate.", "Cooperative housemate.", "Choose tasks together and set times."),
        StudySituation("plan_dinner", "daily_life", "Planning dinner", "Decide what to cook with what is in the fridge.", "Housemate discussing ingredients.", "Suggest a meal and list missing items."),
        // travel (10)
        StudySituation("change_reservation", "travel", "Changing a reservation", "Move the date of a travel booking.", "Reservations agent checking options.", "Compare alternatives and confirm the new date."),
        StudySituation("hotel_problem", "travel", "A problem at the hotel", "Report an issue with your hotel room.", "Receptionist offering a remedy.", "Describe the issue and agree on a fix."),
        StudySituation("ask_directions", "travel", "Asking for directions", "Find a destination in a new town.", "Local person using landmarks.", "Ask, clarify a tricky turn, and confirm the route."),
        StudySituation("missed_connection", "travel", "A missed connection", "A delay made you miss a train or flight.", "Transport agent checking routes.", "Explain the delay and book the next journey."),
        StudySituation("lost_luggage", "travel", "Lost luggage", "Your suitcase did not arrive.", "Baggage-desk agent logging details.", "Describe your bag and arrange delivery updates."),
        StudySituation("buy_ticket", "travel", "Buying a ticket", "Buy a train ticket at a station window.", "Ticket-office clerk.", "Ask about times, fares, and pick a ticket."),
        StudySituation("hotel_check_in", "travel", "Checking in at a hotel", "Arrive with a confirmed reservation.", "Welcoming receptionist.", "Confirm booking and ask about breakfast."),
        StudySituation("taxi_ride", "travel", "Booking a taxi", "Request a pickup for a short trip.", "Taxi dispatcher.", "Give pickup, destination, and confirm arrival."),
        StudySituation("collect_key", "travel", "Collecting a key", "Meet a host for apartment keys.", "Friendly apartment host.", "Clarify entry instructions and key return."),
        StudySituation("local_recommendations", "travel", "Asking what to visit", "Ask a local for relaxed sightseeing tips.", "Local resident.", "Share your tastes and pick a spot to visit."),
        // shopping_services (10)
        StudySituation("return_purchase", "shopping_services", "Returning a purchase", "Return a faulty or unsuitable item.", "Shop assistant.", "Explain the reason and agree on a refund."),
        StudySituation("restaurant_order", "shopping_services", "Ordering at a restaurant", "Order a meal with a dietary preference.", "Server checking ingredients.", "Choose dishes and confirm your preference."),
        StudySituation("phone_contract", "shopping_services", "Choosing a phone contract", "Compare two mobile data plans.", "Shop adviser.", "Describe usage needs and pick a plan."),
        StudySituation("bank_appointment", "shopping_services", "An appointment at the bank", "Ask about opening a basic account.", "Bank employee.", "Ask about fees and required documents."),
        StudySituation("delivery_problem", "shopping_services", "A delivery problem", "Contact support about a missing parcel.", "Support representative.", "Explain the problem and confirm a solution."),
        StudySituation("bakery_purchase", "shopping_services", "Shopping at a bakery", "Buy bread and breakfast items.", "Bakery assistant.", "Ask for quantities, check price, and pay."),
        StudySituation("clothes_shopping", "shopping_services", "Shopping for clothes", "Find an item in your size and colour.", "Shop assistant.", "Ask to try something on and check sizes."),
        StudySituation("cafe_order", "shopping_services", "Ordering at a cafe", "Order coffee and a snack.", "Cafe barista.", "Choose stay or takeaway and finish paying."),
        StudySituation("haircut_appointment", "shopping_services", "Getting a haircut", "Tell a stylist how you want it cut.", "Hairdresser.", "Explain style, length, and preferences."),
        StudySituation("supermarket_help", "shopping_services", "Asking for help at a supermarket", "Locate groceries in an unfamiliar aisle.", "Supermarket clerk.", "Ask where items are and confirm the aisle."),
        // social (10)
        StudySituation("meet_someone", "social", "Meeting someone new", "Chat with a guest at a gathering.", "Friendly guest.", "Introduce yourself and find common ground."),
        StudySituation("make_plans", "social", "Making plans", "Arrange a hangout with a friend.", "Friend with a busy week.", "Negotiate time and place together."),
        StudySituation("decline_invitation", "social", "Declining an invitation", "Turn down an invite warmly.", "Friend inviting you out.", "Decline politely and offer an alternative."),
        StudySituation("resolve_misunderstanding", "social", "Resolving a misunderstanding", "Clarify a confusing message about plans.", "Open-minded friend.", "Clarify intent and agree on the real plan."),
        StudySituation("host_visitors", "social", "Hosting visitors", "Welcome friends staying over.", "Visiting friend.", "Explain house basics and plan a simple outing."),
        StudySituation("congratulate_friend", "social", "Congratulating a friend", "Celebrate a friend's good news.", "Pleased friend.", "Congratulate warmly and ask about plans."),
        StudySituation("hobbies_chat", "social", "Talking about hobbies", "Share what you love doing after work.", "Curious friend.", "Explain why you enjoy a hobby."),
        StudySituation("family_chat", "social", "Talking about your family", "Chat casually about family stories.", "Friendly acquaintance.", "Describe family and ask follow-up questions."),
        StudySituation("invite_friend", "social", "Inviting a friend", "Invite someone out for a drink or meal.", "Friend responding warmly.", "Suggest a venue and lock in a time."),
        StudySituation("choose_gift", "social", "Choosing a gift", "Pick a shared gift for someone.", "Co-shopping friend.", "Compare ideas based on tastes and agree."),
        // work (10)
        StudySituation("introduce_yourself", "work", "Introducing yourself at work", "Meet a teammate on your first day.", "Welcoming colleague.", "Share your role and learn about the team."),
        StudySituation("explain_task", "work", "Explaining a task", "Walk a colleague through an ordinary task.", "Colleague learning the steps.", "Explain purpose, steps, and check clarity."),
        StudySituation("clarify_instructions", "work", "Clarifying instructions", "Ask about one ambiguous detail.", "Manager clarifying scope.", "Spot the ambiguity and confirm the outcome."),
        StudySituation("negotiate_deadline", "work", "Negotiating a deadline", "Ask for a realistic schedule extension.", "Project manager.", "Explain the constraint and propose a new date."),
        StudySituation("share_proposal", "work", "Sharing a proposal", "Pitch a small improvement to a workflow.", "Colleague with a concern.", "Address the concern and agree on a pilot."),
        StudySituation("late_arrival", "work", "Saying you will be late", "Update a teammate about a short delay.", "Understanding colleague.", "Give your ETA and cover immediate next steps."),
        StudySituation("work_update", "work", "Talking about your current work", "Share a quick stand-up style update.", "Interested teammate.", "Summarise progress and next milestone."),
        StudySituation("arrange_meeting", "work", "Arranging a meeting", "Find a slot that works for both people.", "Colleague checking calendar.", "Suggest times and confirm location."),
        StudySituation("colleague_help", "work", "Asking a colleague for help", "Get help with a simple workplace task.", "Helpful colleague.", "Explain what you need and confirm understanding."),
        StudySituation("break_chat", "work", "Chatting during a break", "Make light conversation during coffee break.", "Friendly teammate.", "Start casually and keep the chat flowing."),
    )

    val SITUATION_CATEGORIES: List<Pair<String, String>> = listOf(
        "all" to "All",
        "daily_life" to "Daily Life",
        "travel" to "Travel",
        "shopping_services" to "Shopping",
        "social" to "Social",
        "work" to "Work",
    )

    val ASSESSMENT_BANK: List<AssessmentQuestion> = listOf(
        AssessmentQuestion("q-a1-1", "grammar", CefrLevel.A1, "Choose the most natural greeting for meeting someone in the morning:", listOf("Good morning!", "Good yesterday!", "Very morning!", "Morning bye!"), "Good morning!"),
        AssessmentQuestion("q-a1-2", "vocabulary", CefrLevel.A1, "Which word best completes: 'I ___ a cup of coffee, please.'", listOf("would like", "am go", "sleeping", "window"), "would like"),
        AssessmentQuestion("q-a2-1", "grammar", CefrLevel.A2, "Yesterday we ___ to the station early because it was raining.", listOf("walked", "walk", "walking", "will walk"), "walked"),
        AssessmentQuestion("q-a2-2", "reading", CefrLevel.A2, "Sign reads: 'No exit after 22:00'. What does it mean?", listOf("You cannot leave after 10 PM.", "Tickets cost 22 euros.", "Open all night.", "Wait on platform 10."), "You cannot leave after 10 PM."),
        AssessmentQuestion("q-b1-1", "grammar", CefrLevel.B1, "I've been learning this language ___ two years now.", listOf("for", "since", "during", "from"), "for"),
        AssessmentQuestion("q-b1-2", "vocabulary", CefrLevel.B1, "If I ___ more time this evening, I would practice speaking aloud.", listOf("had", "have", "will have", "am having"), "had"),
        AssessmentQuestion("q-b2-1", "grammar", CefrLevel.B2, "Not until she heard the recording ___ how fast she actually spoke.", listOf("did she realise", "she realised", "she does realise", "had realised she"), "did she realise"),
        AssessmentQuestion("q-b2-2", "reading", CefrLevel.B2, "'His explanation sounded plausible, though a bit hand-wavy.' What is the tone?", listOf("Slightly sceptical", "Completely thrilled", "Furious", "Strictly formal"), "Slightly sceptical"),
        AssessmentQuestion("q-c1-1", "grammar", CefrLevel.C1, "Had it not been for their quick thinking, the deal ___ completely.", listOf("would have collapsed", "will collapse", "collapsed", "has collapsed"), "would have collapsed"),
        AssessmentQuestion("q-c1-2", "vocabulary", CefrLevel.C1, "Which word best matches 'brief and forcefully expressive'?", listOf("trenchant", "rambling", "tepide", "mundane"), "trenchant"),
        AssessmentQuestion("q-c2-1", "grammar", CefrLevel.C2, "So subtle was the shift in register that few listeners noticed the speaker ___ sarcasm.", listOf("verging on", "verged to", "to verge", "had verge"), "verging on"),
        AssessmentQuestion("q-c2-2", "reading", CefrLevel.C2, "'A pyrrhic victory' describes an outcome where:", listOf("The cost outweighs the gain.", "Everyone wins equally.", "The loser quits early.", "Rules change mid-game."), "The cost outweighs the gain."),
    )

    fun scorePlacement(answersByQuestionId: Map<String, String>): CefrLevel {
        var totalCorrect = 0
        for (question in ASSESSMENT_BANK) {
            if (answersByQuestionId[question.id] == question.correct) {
                totalCorrect += 1
            }
        }
        return when {
            totalCorrect >= 11 -> CefrLevel.C2
            totalCorrect >= 9 -> CefrLevel.C1
            totalCorrect >= 7 -> CefrLevel.B2
            totalCorrect >= 5 -> CefrLevel.B1
            totalCorrect >= 3 -> CefrLevel.A2
            else -> CefrLevel.A1
        }
    }

    fun planTemplatesForLevel(level: CefrLevel): List<PlanUnitTemplate> = when (level) {
        CefrLevel.A1 -> listOf(
            PlanUnitTemplate(1, "First Sparks & Introductions", listOf("speaking", "vocabulary", "grammar"), listOf("Introduce yourself naturally", "Greet across formal & casual registers", "Use essential polite requests")),
            PlanUnitTemplate(2, "Everyday Rhythm", listOf("speaking", "listening", "vocabulary"), listOf("Talk about daily routines", "Tell time and schedule meet-ups", "Order food & coffee confidently")),
            PlanUnitTemplate(3, "Getting Around", listOf("speaking", "reading", "grammar"), listOf("Ask and follow clear directions", "Buy tickets and check prices", "Use simple past for yesterday's trip")),
        )
        CefrLevel.A2 -> listOf(
            PlanUnitTemplate(1, "Stories & Memories", listOf("speaking", "grammar", "writing"), listOf("Recount a weekend story", "Link events with clear connectors", "React naturally to news")),
            PlanUnitTemplate(2, "Travel & Friction", listOf("speaking", "listening", "vocabulary"), listOf("Solve hotel or train hiccups", "Compare alternatives politely", "Confirm arrangements accurately")),
            PlanUnitTemplate(3, "Social Comfort", listOf("speaking", "reading", "review"), listOf("Accept or decline invitations warmly", "Talk about hobbies and habits", "Keep small talk flowing")),
        )
        CefrLevel.B1 -> listOf(
            PlanUnitTemplate(1, "Opinions & Reasons", listOf("speaking", "grammar", "reading"), listOf("Defend a preference with reasons", "Use conditionals for hypotheticals", "Spot subtle tone shifts")),
            PlanUnitTemplate(2, "Workplace Clarity", listOf("speaking", "writing", "listening"), listOf("Give concise progress updates", "Clarify ambiguous instructions", "Negotiate timelines diplomatically")),
            PlanUnitTemplate(3, "Spontaneous Flow", listOf("speaking", "vocabulary", "review"), listOf("Paraphrase when stuck for a word", "Self-correct smoothly mid-sentence", "Handle unexpected follow-ups")),
        )
        CefrLevel.B2 -> listOf(
            PlanUnitTemplate(1, "Nuance & Persuasion", listOf("speaking", "grammar", "reading"), listOf("Pitch ideas with balanced trade-offs", "Hedging and diplomatic disagreement", "Refine collocations and idioms")),
            PlanUnitTemplate(2, "Precision Storytelling", listOf("speaking", "listening", "writing"), listOf("Contrast perspectives effortlessly", "Use inversion and emphasis cleanly", "Adjust register on the fly")),
            PlanUnitTemplate(3, "High-Speed Debating", listOf("speaking", "vocabulary", "review"), listOf("Rebut politely without losing momentum", "Cut filler phrases dramatically", "Sound crisp under time pressure")),
        )
        CefrLevel.C1, CefrLevel.C2 -> listOf(
            PlanUnitTemplate(1, "Register & Rhetoric", listOf("speaking", "reading", "writing"), listOf("Command humour, understatement, and irony", "Eliminate subtle L1 calques", "Structure persuasive arguments crisply")),
            PlanUnitTemplate(2, "Idiomatic Fluency", listOf("speaking", "listening", "vocabulary"), listOf("Deploy natural discourse markers", "Navigate rapid colloquial speech", "Choose exact lexical shades")),
            PlanUnitTemplate(3, "Surgical Mastery", listOf("speaking", "grammar", "review"), listOf("Self-edit cadence and prosody", "Handle sensitive negotiations deftly", "Maintain precision in spontaneous debate")),
        )
    }

    fun starterCardsFor(languageCode: String): List<GeneratedCardDraft> = when {
        languageCode.startsWith("es") -> listOf(
            GeneratedCardDraft("Chispa", "A spark of wit, energy, or inspiration", "Spark", "Esa respuesta tuvo mucha chispa."),
            GeneratedCardDraft("Dar la vuelta", "To take a stroll or turn something around", "Go for a walk", "Vamos a dar la vuelta después de cenar."),
            GeneratedCardDraft("Por si acaso", "Just in case, as a precaution", "Just in case", "Lleva paraguas por si acaso."),
            GeneratedCardDraft("Quedarse en blanco", "To draw a blank while speaking", "Go blank", "Cuando empezó el examen, me quedé en blanco."),
        )
        languageCode.startsWith("fr") -> listOf(
            GeneratedCardDraft("Étincelle", "A spark, literal or figurative", "Spark", "Son discours manquait d'une petite étincelle."),
            GeneratedCardDraft("Au fait", "Used to introduce a side remark", "By the way", "Au fait, tu viens ce soir ?"),
            GeneratedCardDraft("Avoir un trou", "To momentarily forget a word", "Draw a blank", "Désolé, j'ai un trou de mémoire."),
            GeneratedCardDraft("Se débrouiller", "To manage or figure things out", "Get by", "Je me débrouille assez bien en français."),
        )
        languageCode.startsWith("de") -> listOf(
            GeneratedCardDraft("Funke", "A spark or flicker", "Spark", "Der Funke ist sofort übergesprungen."),
            GeneratedCardDraft("Übrigens", "Introduces a useful tangent", "By the way", "Übrigens, dein Akzent wird immer besser."),
            GeneratedCardDraft("Sich auskennen", "To know one's way around a topic", "Know well", "Du kennst dich hier richtig gut aus."),
            GeneratedCardDraft("Genau", "Exact agreement or confirmation", "Exactly", "Genau das wollte ich sagen!"),
        )
        languageCode.startsWith("ja") -> listOf(
            GeneratedCardDraft("なるほど (naruhodo)", "Shows you understood an explanation", "I see / makes sense", "なるほど、そういう意味だったのか。"),
            GeneratedCardDraft("とりあえず (toriaezu)", "For now / to start with", "For the time being", "とりあえずコーヒーを頼みましょう。"),
            GeneratedCardDraft("もったいない (mottainai)", "Regret at wasting something good", "What a waste", "時間を無駄にするのはもったいないよ。"),
            GeneratedCardDraft("ちなみに (chinamini)", "Adds a quick side note", "By the way", "ちなみに、明日は雨らしいです。"),
        )
        languageCode.startsWith("it") -> listOf(
            GeneratedCardDraft("Scintilla", "A bright spark", "Spark", "Serve solo una scintilla per iniziare."),
            GeneratedCardDraft("A proposito", "Connecting to a related thought", "By the way", "A proposito, come è andato il viaggio?"),
            GeneratedCardDraft("Cavarsela", "To manage well despite difficulty", "Get by", "Me la cavo bene con l'italiano."),
            GeneratedCardDraft("Figurati", "Warm dismissal of thanks or apology", "No worries / don't mention it", "Grazie mille! — Ma figurati!"),
        )
        languageCode.startsWith("pt") -> listOf(
            GeneratedCardDraft("Faísca", "A spark of fire or energy", "Spark", "A conversa ganhou uma faísca nova."),
            GeneratedCardDraft("Aliás", "Adds a sharp clarification", "By the way", "Aliás, gostei muito dessa expressão."),
            GeneratedCardDraft("Dar um jeito", "To find a clever workaround", "Figure it out", "Não se preocupe, a gente dá um jeito."),
            GeneratedCardDraft("Fazer sentido", "To be logical or coherent", "Make sense", "Agora essa regra faz todo sentido."),
        )
        languageCode.startsWith("ko") -> listOf(
            GeneratedCardDraft("그러니까 (geureonikka)", "Connects your point smoothly", "So / I mean", "그러니까 연습이 제일 중요해요."),
            GeneratedCardDraft("어차피 (eochapi)", "Regardless of what happens", "Anyway", "어차피 오늘 해야 하는 일이에요."),
            GeneratedCardDraft("솔직히 (soljiki)", "Signals candid honesty", "Honestly", "솔직히 처음에는 조금 어려웠어요."),
            GeneratedCardDraft("혹시 (hoksi)", "Softens a question politely", "By any chance", "혹시 다시 말해 줄 수 있어요?"),
        )
        languageCode.startsWith("zh") -> listOf(
            GeneratedCardDraft("顺便 (shùnbiàn)", "Doing something along the way", "By the way", "我顺便帮你买一杯咖啡。"),
            GeneratedCardDraft("其实 (qíshí)", "Introducing the real nuance", "Actually", "其实这个问题并不难。"),
            GeneratedCardDraft("怪不得 (guàibudé)", "Realising why something happened", "No wonder", "怪不得你这么熟练！"),
            GeneratedCardDraft("凑合 (còuhé)", "Passable or just good enough", "Make do", "这个发音还算凑合，再练一下！"),
        )
        languageCode == "en-US" -> listOf(
            GeneratedCardDraft("Cut corners", "Skip steps to save effort or time", "Take shortcuts", "Don't cut corners on verb tenses today."),
            GeneratedCardDraft("Hit the nail on the head", "Describe something with exact precision", "Spot on", "You hit the nail on the head with that phrasing."),
            GeneratedCardDraft("Wing it", "Improvise without much prep", "Improvise", "I forgot my notes, so I'm going to wing it."),
            GeneratedCardDraft("Long story short", "Skip straight to the takeaway", "In short", "Long story short, we caught the last train."),
        )
        else -> listOf(
            GeneratedCardDraft("Spot on", "Completely accurate or exact", "Exact / right on target", "That pronunciation was spot on!"),
            GeneratedCardDraft("Have a go", "Make an honest attempt at something", "Give it a try", "Don't be shy — have a go in English."),
            GeneratedCardDraft("Straight away", "Immediately without delay", "Right away", "Let's fix that preposition straight away."),
            GeneratedCardDraft("Keep your chin up", "Stay cheerful after a setback", "Stay positive", "One dodgy verb tense won't sink you — keep your chin up."),
        )
    }
}
