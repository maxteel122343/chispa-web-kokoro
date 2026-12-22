import type {
  AssessmentQuestion,
  CefrLevel,
  GeneratedCardDraft,
  PlanUnitTemplate,
  StudySituation,
} from './models'

export const SITUATIONS: StudySituation[] = [
  // daily_life (10)
  { id: 'medical_appointment', category: 'daily_life', title: 'Booking a medical appointment', scenario: 'Call a clinic to arrange a routine check-up.', role: 'Receptionist offering times.', objective: 'Explain your reason and confirm an appointment.' },
  { id: 'neighbour_problem', category: 'daily_life', title: 'A problem with a neighbour', scenario: 'Discuss repeated evening noise politely.', role: 'Neighbour with their own routine.', objective: 'Explain the issue and agree on a compromise.' },
  { id: 'flat_viewing', category: 'daily_life', title: 'Viewing a flat', scenario: 'Visit a flat you might rent.', role: 'Estate agent answering questions.', objective: 'Ask about rent, conditions, and next steps.' },
  { id: 'school_meeting', category: 'daily_life', title: 'A school meeting', scenario: "Meet about a child's classroom progress.", role: 'Teacher discussing progress.', objective: 'Explain a concern and agree on follow-up.' },
  { id: 'household_repair', category: 'daily_life', title: 'Arranging a household repair', scenario: 'Arrange help for a broken appliance.', role: 'Repair technician checking times.', objective: 'Describe the fault, timing, and cost.' },
  { id: 'recount_day', category: 'daily_life', title: 'Talking about your day', scenario: 'Catch up with a friend at the end of the day.', role: 'Friend listening and sharing.', objective: 'Describe what you did and react naturally.' },
  { id: 'weather_chat', category: 'daily_life', title: 'Talking about the weather', scenario: "Chat with a neighbour about today's weather.", role: 'Friendly neighbour making small talk.', objective: 'Describe the weather and how it shifts your plans.' },
  { id: 'daily_routine', category: 'daily_life', title: 'Talking about your routine', scenario: 'Talk about a normal weekday schedule.', role: 'Acquaintance comparing routines.', objective: 'Describe usual times and activities.' },
  { id: 'household_chores', category: 'daily_life', title: 'Sharing household chores', scenario: 'Divide chores with a housemate.', role: 'Cooperative housemate.', objective: 'Choose tasks together and set times.' },
  { id: 'plan_dinner', category: 'daily_life', title: 'Planning dinner', scenario: 'Decide what to cook with what is in the fridge.', role: 'Housemate discussing ingredients.', objective: 'Suggest a meal and list missing items.' },
  // travel (10)
  { id: 'change_reservation', category: 'travel', title: 'Changing a reservation', scenario: 'Move the date of a travel booking.', role: 'Reservations agent checking options.', objective: 'Compare alternatives and confirm the new date.' },
  { id: 'hotel_problem', category: 'travel', title: 'A problem at the hotel', scenario: 'Report an issue with your hotel room.', role: 'Receptionist offering a remedy.', objective: 'Describe the issue and agree on a fix.' },
  { id: 'ask_directions', category: 'travel', title: 'Asking for directions', scenario: 'Find a destination in a new town.', role: 'Local person using landmarks.', objective: 'Ask, clarify a tricky turn, and confirm the route.' },
  { id: 'missed_connection', category: 'travel', title: 'A missed connection', scenario: 'A delay made you miss a train or flight.', role: 'Transport agent checking routes.', objective: 'Explain the delay and book the next journey.' },
  { id: 'lost_luggage', category: 'travel', title: 'Lost luggage', scenario: 'Your suitcase did not arrive.', role: 'Baggage-desk agent logging details.', objective: 'Describe your bag and arrange delivery updates.' },
  { id: 'buy_ticket', category: 'travel', title: 'Buying a ticket', scenario: 'Buy a train ticket at a station window.', role: 'Ticket-office clerk.', objective: 'Ask about times, fares, and pick a ticket.' },
  { id: 'hotel_check_in', category: 'travel', title: 'Checking in at a hotel', scenario: 'Arrive with a confirmed reservation.', role: 'Welcoming receptionist.', objective: 'Confirm booking and ask about breakfast.' },
  { id: 'taxi_ride', category: 'travel', title: 'Booking a taxi', scenario: 'Request a pickup for a short trip.', role: 'Taxi dispatcher.', objective: 'Give pickup, destination, and confirm arrival.' },
  { id: 'collect_key', category: 'travel', title: 'Collecting a key', scenario: 'Meet a host for apartment keys.', role: 'Friendly apartment host.', objective: 'Clarify entry instructions and key return.' },
  { id: 'local_recommendations', category: 'travel', title: 'Asking what to visit', scenario: 'Ask a local for relaxed sightseeing tips.', role: 'Local resident.', objective: 'Share your tastes and pick a spot to visit.' },
  // shopping_services (10)
  { id: 'return_purchase', category: 'shopping_services', title: 'Returning a purchase', scenario: 'Return a faulty or unsuitable item.', role: 'Shop assistant.', objective: 'Explain the reason and agree on a refund.' },
  { id: 'restaurant_order', category: 'shopping_services', title: 'Ordering at a restaurant', scenario: 'Order a meal with a dietary preference.', role: 'Server checking ingredients.', objective: 'Choose dishes and confirm your preference.' },
  { id: 'phone_contract', category: 'shopping_services', title: 'Choosing a phone contract', scenario: 'Compare two mobile data plans.', role: 'Shop adviser.', objective: 'Describe usage needs and pick a plan.' },
  { id: 'bank_appointment', category: 'shopping_services', title: 'An appointment at the bank', scenario: 'Ask about opening a basic account.', role: 'Bank employee.', objective: 'Ask about fees and required documents.' },
  { id: 'delivery_problem', category: 'shopping_services', title: 'A delivery problem', scenario: 'Contact support about a missing parcel.', role: 'Support representative.', objective: 'Explain the problem and confirm a solution.' },
  { id: 'bakery_purchase', category: 'shopping_services', title: 'Shopping at a bakery', scenario: 'Buy bread and breakfast items.', role: 'Bakery assistant.', objective: 'Ask for quantities, check price, and pay.' },
  { id: 'clothes_shopping', category: 'shopping_services', title: 'Shopping for clothes', scenario: 'Find an item in your size and colour.', role: 'Shop assistant.', objective: 'Ask to try something on and check sizes.' },
  { id: 'cafe_order', category: 'shopping_services', title: 'Ordering at a cafe', scenario: 'Order coffee and a snack.', role: 'Cafe barista.', objective: 'Choose stay or takeaway and finish paying.' },
  { id: 'haircut_appointment', category: 'shopping_services', title: 'Getting a haircut', scenario: 'Tell a stylist how you want it cut.', role: 'Hairdresser.', objective: 'Explain style, length, and preferences.' },
  { id: 'supermarket_help', category: 'shopping_services', title: 'Asking for help at a supermarket', scenario: 'Locate groceries in an unfamiliar aisle.', role: 'Supermarket clerk.', objective: 'Ask where items are and confirm the aisle.' },
  // social (10)
  { id: 'meet_someone', category: 'social', title: 'Meeting someone new', scenario: 'Chat with a guest at a gathering.', role: 'Friendly guest.', objective: 'Introduce yourself and find common ground.' },
  { id: 'make_plans', category: 'social', title: 'Making plans', scenario: 'Arrange a hangout with a friend.', role: 'Friend with a busy week.', objective: 'Negotiate time and place together.' },
  { id: 'decline_invitation', category: 'social', title: 'Declining an invitation', scenario: 'Turn down an invite warmly.', role: 'Friend inviting you out.', objective: 'Decline politely and offer an alternative.' },
  { id: 'resolve_misunderstanding', category: 'social', title: 'Resolving a misunderstanding', scenario: 'Clarify a confusing message about plans.', role: 'Open-minded friend.', objective: 'Clarify intent and agree on the real plan.' },
  { id: 'host_visitors', category: 'social', title: 'Hosting visitors', scenario: 'Welcome friends staying over.', role: 'Visiting friend.', objective: 'Explain house basics and plan a simple outing.' },
  { id: 'congratulate_friend', category: 'social', title: 'Congratulating a friend', scenario: "Celebrate a friend's good news.", role: 'Pleased friend.', objective: 'Congratulate warmly and ask about plans.' },
  { id: 'hobbies_chat', category: 'social', title: 'Talking about hobbies', scenario: 'Share what you love doing after work.', role: 'Curious friend.', objective: 'Explain why you enjoy a hobby.' },
  { id: 'family_chat', category: 'social', title: 'Talking about your family', scenario: 'Chat casually about family stories.', role: 'Friendly acquaintance.', objective: 'Describe family and ask follow-up questions.' },
  { id: 'invite_friend', category: 'social', title: 'Inviting a friend', scenario: 'Invite someone out for a drink or meal.', role: 'Friend responding warmly.', objective: 'Suggest a venue and lock in a time.' },
  { id: 'choose_gift', category: 'social', title: 'Choosing a gift', scenario: 'Pick a shared gift for someone.', role: 'Co-shopping friend.', objective: 'Compare ideas based on tastes and agree.' },
  // work (10)
  { id: 'introduce_yourself', category: 'work', title: 'Introducing yourself at work', scenario: 'Meet a teammate on your first day.', role: 'Welcoming colleague.', objective: 'Share your role and learn about the team.' },
  { id: 'explain_task', category: 'work', title: 'Explaining a task', scenario: 'Walk a colleague through an ordinary task.', role: 'Colleague learning the steps.', objective: 'Explain purpose, steps, and check clarity.' },
  { id: 'clarify_instructions', category: 'work', title: 'Clarifying instructions', scenario: 'Ask about one ambiguous detail.', role: 'Manager clarifying scope.', objective: 'Spot the ambiguity and confirm the outcome.' },
  { id: 'negotiate_deadline', category: 'work', title: 'Negotiating a deadline', scenario: 'Ask for a realistic schedule extension.', role: 'Project manager.', objective: 'Explain the constraint and propose a new date.' },
  { id: 'share_proposal', category: 'work', title: 'Sharing a proposal', scenario: 'Pitch a small improvement to a workflow.', role: 'Colleague with a concern.', objective: 'Address the concern and agree on a pilot.' },
  { id: 'late_arrival', category: 'work', title: 'Saying you will be late', scenario: 'Update a teammate about a short delay.', role: 'Understanding colleague.', objective: 'Give your ETA and cover immediate next steps.' },
  { id: 'work_update', category: 'work', title: 'Talking about your current work', scenario: 'Share a quick stand-up style update.', role: 'Interested teammate.', objective: 'Summarise progress and next milestone.' },
  { id: 'arrange_meeting', category: 'work', title: 'Arranging a meeting', scenario: 'Find a slot that works for both people.', role: 'Colleague checking calendar.', objective: 'Suggest times and confirm location.' },
  { id: 'colleague_help', category: 'work', title: 'Asking a colleague for help', scenario: 'Get help with a simple workplace task.', role: 'Helpful colleague.', objective: 'Explain what you need and confirm understanding.' },
  { id: 'break_chat', category: 'work', title: 'Chatting during a break', scenario: 'Make light conversation during coffee break.', role: 'Friendly teammate.', objective: 'Start casually and keep the chat flowing.' },
]

export const SITUATION_CATEGORIES: Array<{ id: string; label: string }> = [
  { id: 'all', label: 'All' },
  { id: 'daily_life', label: 'Daily Life' },
  { id: 'travel', label: 'Travel' },
  { id: 'shopping_services', label: 'Shopping' },
  { id: 'social', label: 'Social' },
  { id: 'work', label: 'Work' },
]

export const ASSESSMENT_BANK: AssessmentQuestion[] = [
  { id: 'q-a1-1', skill: 'grammar', difficulty: 'A1', prompt: 'Choose the most natural greeting for meeting someone in the morning:', options: ['Good morning!', 'Good yesterday!', 'Very morning!', 'Morning bye!'], correct: 'Good morning!' },
  { id: 'q-a1-2', skill: 'vocabulary', difficulty: 'A1', prompt: "Which word best completes: 'I ___ a cup of coffee, please.'", options: ['would like', 'am go', 'sleeping', 'window'], correct: 'would like' },
  { id: 'q-a2-1', skill: 'grammar', difficulty: 'A2', prompt: 'Yesterday we ___ to the station early because it was raining.', options: ['walked', 'walk', 'walking', 'will walk'], correct: 'walked' },
  { id: 'q-a2-2', skill: 'reading', difficulty: 'A2', prompt: "Sign reads: 'No exit after 22:00'. What does it mean?", options: ['You cannot leave after 10 PM.', 'Tickets cost 22 euros.', 'Open all night.', 'Wait on platform 10.'], correct: 'You cannot leave after 10 PM.' },
  { id: 'q-b1-1', skill: 'grammar', difficulty: 'B1', prompt: "I've been learning this language ___ two years now.", options: ['for', 'since', 'during', 'from'], correct: 'for' },
  { id: 'q-b1-2', skill: 'vocabulary', difficulty: 'B1', prompt: 'If I ___ more time this evening, I would practice speaking aloud.', options: ['had', 'have', 'will have', 'am having'], correct: 'had' },
  { id: 'q-b2-1', skill: 'grammar', difficulty: 'B2', prompt: 'Not until she heard the recording ___ how fast she actually spoke.', options: ['did she realise', 'she realised', 'she does realise', 'had realised she'], correct: 'did she realise' },
  { id: 'q-b2-2', skill: 'reading', difficulty: 'B2', prompt: "'His explanation sounded plausible, though a bit hand-wavy.' What is the tone?", options: ['Slightly sceptical', 'Completely thrilled', 'Furious', 'Strictly formal'], correct: 'Slightly sceptical' },
  { id: 'q-c1-1', skill: 'grammar', difficulty: 'C1', prompt: 'Had it not been for their quick thinking, the deal ___ completely.', options: ['would have collapsed', 'will collapse', 'collapsed', 'has collapsed'], correct: 'would have collapsed' },
  { id: 'q-c1-2', skill: 'vocabulary', difficulty: 'C1', prompt: "Which word best matches 'brief and forcefully expressive'?", options: ['trenchant', 'rambling', 'tepide', 'mundane'], correct: 'trenchant' },
  { id: 'q-c2-1', skill: 'grammar', difficulty: 'C2', prompt: 'So subtle was the shift in register that few listeners noticed the speaker ___ sarcasm.', options: ['verging on', 'verged to', 'to verge', 'had verge'], correct: 'verging on' },
  { id: 'q-c2-2', skill: 'reading', difficulty: 'C2', prompt: "'A pyrrhic victory' describes an outcome where:", options: ['The cost outweighs the gain.', 'Everyone wins equally.', 'The loser quits early.', 'Rules change mid-game.'], correct: 'The cost outweighs the gain.' },
]

export function scorePlacement(answersByQuestionId: Record<string, string>): CefrLevel {
  let totalCorrect = 0
  for (const question of ASSESSMENT_BANK) {
    if (answersByQuestionId[question.id] === question.correct) {
      totalCorrect += 1
    }
  }
  if (totalCorrect >= 11) return 'C2'
  if (totalCorrect >= 9) return 'C1'
  if (totalCorrect >= 7) return 'B2'
  if (totalCorrect >= 5) return 'B1'
  if (totalCorrect >= 3) return 'A2'
  return 'A1'
}

export function planTemplatesForLevel(level: CefrLevel): PlanUnitTemplate[] {
  switch (level) {
    case 'A1':
      return [
        { unitNumber: 1, title: 'First Sparks & Introductions', lessonTypes: ['speaking', 'vocabulary', 'grammar'], objectives: ['Introduce yourself naturally', 'Greet across formal & casual registers', 'Use essential polite requests'] },
        { unitNumber: 2, title: 'Everyday Rhythm', lessonTypes: ['speaking', 'listening', 'vocabulary'], objectives: ['Talk about daily routines', 'Tell time and schedule meet-ups', 'Order food & coffee confidently'] },
        { unitNumber: 3, title: 'Getting Around', lessonTypes: ['speaking', 'reading', 'grammar'], objectives: ['Ask and follow clear directions', 'Buy tickets and check prices', "Use simple past for yesterday's trip"] },
      ]
    case 'A2':
      return [
        { unitNumber: 1, title: 'Stories & Memories', lessonTypes: ['speaking', 'grammar', 'writing'], objectives: ['Recount a weekend story', 'Link events with clear connectors', 'React naturally to news'] },
        { unitNumber: 2, title: 'Travel & Friction', lessonTypes: ['speaking', 'listening', 'vocabulary'], objectives: ['Solve hotel or train hiccups', 'Compare alternatives politely', 'Confirm arrangements accurately'] },
        { unitNumber: 3, title: 'Social Comfort', lessonTypes: ['speaking', 'reading', 'review'], objectives: ['Accept or decline invitations warmly', 'Talk about hobbies and habits', 'Keep small talk flowing'] },
      ]
    case 'B1':
      return [
        { unitNumber: 1, title: 'Opinions & Reasons', lessonTypes: ['speaking', 'grammar', 'reading'], objectives: ['Defend a preference with reasons', 'Use conditionals for hypotheticals', 'Spot subtle tone shifts'] },
        { unitNumber: 2, title: 'Workplace Clarity', lessonTypes: ['speaking', 'writing', 'listening'], objectives: ['Give concise progress updates', 'Clarify ambiguous instructions', 'Negotiate timelines diplomatically'] },
        { unitNumber: 3, title: 'Spontaneous Flow', lessonTypes: ['speaking', 'vocabulary', 'review'], objectives: ['Paraphrase when stuck for a word', 'Self-correct smoothly mid-sentence', 'Handle unexpected follow-ups'] },
      ]
    case 'B2':
      return [
        { unitNumber: 1, title: 'Nuance & Persuasion', lessonTypes: ['speaking', 'grammar', 'reading'], objectives: ['Pitch ideas with balanced trade-offs', 'Hedging and diplomatic disagreement', 'Refine collocations and idioms'] },
        { unitNumber: 2, title: 'Precision Storytelling', lessonTypes: ['speaking', 'listening', 'writing'], objectives: ['Contrast perspectives effortlessly', 'Use inversion and emphasis cleanly', 'Adjust register on the fly'] },
        { unitNumber: 3, title: 'High-Speed Debating', lessonTypes: ['speaking', 'vocabulary', 'review'], objectives: ['Rebut politely without losing momentum', 'Cut filler phrases dramatically', 'Sound crisp under time pressure'] },
      ]
    case 'C1':
    case 'C2':
      return [
        { unitNumber: 1, title: 'Register & Rhetoric', lessonTypes: ['speaking', 'reading', 'writing'], objectives: ['Command humour, understatement, and irony', 'Eliminate subtle L1 calques', 'Structure persuasive arguments crisply'] },
        { unitNumber: 2, title: 'Idiomatic Fluency', lessonTypes: ['speaking', 'listening', 'vocabulary'], objectives: ['Deploy natural discourse markers', 'Navigate rapid colloquial speech', 'Choose exact lexical shades'] },
        { unitNumber: 3, title: 'Surgical Mastery', lessonTypes: ['speaking', 'grammar', 'review'], objectives: ['Self-edit cadence and prosody', 'Handle sensitive negotiations deftly', 'Maintain precision in spontaneous debate'] },
      ]
  }
}

export function starterCardsFor(languageCode: string): GeneratedCardDraft[] {
  if (languageCode.startsWith('es')) {
    return [
      { word: 'Chispa', definition: 'A spark of wit, energy, or inspiration', translation: 'Spark', exampleSentence: 'Esa respuesta tuvo mucha chispa.' },
      { word: 'Dar la vuelta', definition: 'To take a stroll or turn something around', translation: 'Go for a walk', exampleSentence: 'Vamos a dar la vuelta después de cenar.' },
      { word: 'Por si acaso', definition: 'Just in case, as a precaution', translation: 'Just in case', exampleSentence: 'Lleva paraguas por si acaso.' },
      { word: 'Quedarse en blanco', definition: 'To draw a blank while speaking', translation: 'Go blank', exampleSentence: 'Cuando empezó el examen, me quedé en blanco.' },
    ]
  }
  if (languageCode.startsWith('fr')) {
    return [
      { word: 'Étincelle', definition: 'A spark, literal or figurative', translation: 'Spark', exampleSentence: "Son discours manquait d'une petite étincelle." },
      { word: 'Au fait', definition: 'Used to introduce a side remark', translation: 'By the way', exampleSentence: 'Au fait, tu viens ce soir ?' },
      { word: 'Avoir un trou', definition: 'To momentarily forget a word', translation: 'Draw a blank', exampleSentence: "Désolé, j'ai un trou de mémoire." },
      { word: 'Se débrouiller', definition: 'To manage or figure things out', translation: 'Get by', exampleSentence: 'Je me débrouille assez bien en français.' },
    ]
  }
  if (languageCode.startsWith('de')) {
    return [
      { word: 'Funke', definition: 'A spark or flicker', translation: 'Spark', exampleSentence: 'Der Funke ist sofort übergesprungen.' },
      { word: 'Übrigens', definition: 'Introduces a useful tangent', translation: 'By the way', exampleSentence: 'Übrigens, dein Akzent wird immer besser.' },
      { word: 'Sich auskennen', definition: "To know one's way around a topic", translation: 'Know well', exampleSentence: 'Du kennst dich hier richtig gut aus.' },
      { word: 'Genau', definition: 'Exact agreement or confirmation', translation: 'Exactly', exampleSentence: 'Genau das wollte ich sagen!' },
    ]
  }
  if (languageCode.startsWith('ja')) {
    return [
      { word: 'なるほど (naruhodo)', definition: 'Shows you understood an explanation', translation: 'I see / makes sense', exampleSentence: 'なるほど、そういう意味だったのか。' },
      { word: 'とりあえず (toriaezu)', definition: 'For now / to start with', translation: 'For the time being', exampleSentence: 'とりあえずコーヒーを頼みましょう。' },
      { word: 'もったいない (mottainai)', definition: 'Regret at wasting something good', translation: 'What a waste', exampleSentence: '時間を無駄にするのはもったいないよ。' },
      { word: 'ちなみに (chinamini)', definition: 'Adds a quick side note', translation: 'By the way', exampleSentence: 'ちなみに、明日は雨らしいです。' },
    ]
  }
  if (languageCode.startsWith('it')) {
    return [
      { word: 'Scintilla', definition: 'A bright spark', translation: 'Spark', exampleSentence: 'Serve solo una scintilla per iniziare.' },
      { word: 'A proposito', definition: 'Connecting to a related thought', translation: 'By the way', exampleSentence: 'A proposito, come è andato il viaggio?' },
      { word: 'Cavarsela', definition: 'To manage well despite difficulty', translation: 'Get by', exampleSentence: "Me la cavo bene con l'italiano." },
      { word: 'Figurati', definition: 'Warm dismissal of thanks or apology', translation: "No worries / don't mention it", exampleSentence: 'Grazie mille! — Ma figurati!' },
    ]
  }
  if (languageCode.startsWith('pt')) {
    return [
      { word: 'Faísca', definition: 'A spark of fire or energy', translation: 'Spark', exampleSentence: 'A conversa ganhou uma faísca nova.' },
      { word: 'Aliás', definition: 'Adds a sharp clarification', translation: 'By the way', exampleSentence: 'Aliás, gostei muito dessa expressão.' },
      { word: 'Dar um jeito', definition: 'To find a clever workaround', translation: 'Figure it out', exampleSentence: 'Não se preocupe, a gente dá um jeito.' },
      { word: 'Fazer sentido', definition: 'To be logical or coherent', translation: 'Make sense', exampleSentence: 'Agora essa regra faz todo sentido.' },
    ]
  }
  if (languageCode.startsWith('ko')) {
    return [
      { word: '그러니까 (geureonikka)', definition: 'Connects your point smoothly', translation: 'So / I mean', exampleSentence: '그러니까 연습이 제일 중요해요.' },
      { word: '어차피 (eochapi)', definition: 'Regardless of what happens', translation: 'Anyway', exampleSentence: '어차피 오늘 해야 하는 일이에요.' },
      { word: '솔직히 (soljiki)', definition: 'Signals candid honesty', translation: 'Honestly', exampleSentence: '솔직히 처음에는 조금 어려웠어요.' },
      { word: '혹시 (hoksi)', definition: 'Softens a question politely', translation: 'By any chance', exampleSentence: '혹시 다시 말해 줄 수 있어요?' },
    ]
  }
  if (languageCode.startsWith('zh')) {
    return [
      { word: '顺便 (shùnbiàn)', definition: 'Doing something along the way', translation: 'By the way', exampleSentence: '我顺便帮你买一杯咖啡。' },
      { word: '其实 (qíshí)', definition: 'Introducing the real nuance', translation: 'Actually', exampleSentence: '其实这个问题并不难。' },
      { word: '怪不得 (guàibudé)', definition: 'Realising why something happened', translation: 'No wonder', exampleSentence: '怪不得你这么熟练！' },
      { word: '凑合 (còuhé)', definition: 'Passable or just good enough', translation: 'Make do', exampleSentence: '这个发音还算凑合，再练一下！' },
    ]
  }
  if (languageCode === 'en-US') {
    return [
      { word: 'Cut corners', definition: 'Skip steps to save effort or time', translation: 'Take shortcuts', exampleSentence: "Don't cut corners on verb tenses today." },
      { word: 'Hit the nail on the head', definition: 'Describe something with exact precision', translation: 'Spot on', exampleSentence: 'You hit the nail on the head with that phrasing.' },
      { word: 'Wing it', definition: 'Improvise without much prep', translation: 'Improvise', exampleSentence: "I forgot my notes, so I'm going to wing it." },
      { word: 'Long story short', definition: 'Skip straight to the takeaway', translation: 'In short', exampleSentence: 'Long story short, we caught the last train.' },
    ]
  }
  // Canonical default en-GB
  return [
    { word: 'Spot on', definition: 'Completely accurate or exact', translation: 'Exact / right on target', exampleSentence: 'That pronunciation was spot on!' },
    { word: 'Have a go', definition: 'Make an honest attempt at something', translation: 'Give it a try', exampleSentence: "Don't be shy — have a go in English." },
    { word: 'Straight away', definition: 'Immediately without delay', translation: 'Right away', exampleSentence: "Let's fix that preposition straight away." },
    { word: 'Keep your chin up', definition: 'Stay cheerful after a setback', translation: 'Stay positive', exampleSentence: "One dodgy verb tense won't sink you — keep your chin up." },
  ]
}
