package com.knowra.feature.chat.presentation

import com.knowra.core.common.AppError
import com.knowra.core.common.model.VoiceLanguage
import com.knowra.core.common.model.spokenList

/** What Knowra says when it carries out a spoken command. */
internal interface SpokenReplies {
    val nothingToSave: String
    val alreadySaved: String
    val saved: String
    val nothingToRepeat: String
    val nothingSaved: String
    val savedAnswerGone: String
    val newChat: String
    val noChats: String
    val noTopics: String
    val whichTopicToFollow: String
    val whichTopicToUnfollow: String
    val whatToNote: String
    val noNotes: String
    val noSuchNote: String
    val confirmClearingChats: String
    val chatsCleared: String
    val nothingDeleted: String
    val voiceChanged: String
    val languageChanged: String
    val reminderOn: String
    val reminderOff: String

    fun noAnswer(error: AppError): String
    fun savedAnswers(titles: List<String>): String
    fun lastChat(title: String): String
    fun topics(names: List<String>): String
    fun following(topic: String): String
    fun unfollowed(topic: String): String
    fun wasNotFollowing(topic: String): String
    fun noted(note: String): String
    fun noteDeleted(note: String): String
    fun severalNotesMatch(count: Int): String
    fun notes(notes: List<String>): String
    fun knownAbout(subject: String, notes: List<String>, answers: List<Pair<String, String>>): String

    companion object {
        fun of(language: VoiceLanguage): SpokenReplies = when (language) {
            VoiceLanguage.ENGLISH -> EnglishReplies
            VoiceLanguage.BENGALI -> BengaliReplies
            VoiceLanguage.HINDI -> HindiReplies
        }
    }
}

/** How many titles, notes and answers are read before it gets too long to listen to. */
private const val MAX_TITLES = 3
private const val MAX_NOTES = 5
private const val MAX_ANSWERS = 2

private fun sentence(text: String, end: String = ".") = text.trim().trimEnd('.', '?', '!', '।', ' ') + end

private object EnglishReplies : SpokenReplies {
    override val nothingToSave = "There's no answer to save yet."
    override val alreadySaved = "That's already in your library."
    override val saved = "Saved to your library."
    override val nothingToRepeat = "There's no answer to repeat yet."
    override val nothingSaved = "You haven't saved any answers yet. After an answer, say: save this."
    override val savedAnswerGone = "That answer isn't in your library anymore."
    override val newChat = "Okay, new chat. What would you like to know?"
    override val noChats = "You don't have any chats yet."
    override val noTopics =
        "You aren't following any topics yet. Say follow, and then a topic. For example: follow quantum computing."
    override val whichTopicToFollow = "Which topic? Say follow, and then its name."
    override val whichTopicToUnfollow = "Which topic? Say unfollow, and then its name."
    override val whatToNote = "What should I note? Say: take a note, and then your note."
    override val noNotes = "You don't have any notes yet. Say: take a note, and then your note."
    override val noSuchNote = "I couldn't find a note about that."
    override val confirmClearingChats =
        "This deletes all your chats from this phone and your account. Saved answers, notes and topics stay. Say yes to delete them."
    override val chatsCleared = "All your chats were deleted."
    override val nothingDeleted = "Okay, nothing was deleted."
    override val voiceChanged = "Okay, I'll speak like this from now on."
    override val languageChanged = "Okay, let's speak English."
    override val reminderOn = "Okay, I'll remind you of your briefing every morning."
    override val reminderOff = "Okay, no more briefing reminders."

    private const val HOW_TO_HEAR_IT = "To hear the newest one, say: read my saved answer."

    override fun noAnswer(error: AppError) = when (error) {
        is AppError.AIError.RateLimited -> "The AI models are at their limit right now. Please try again in a few minutes."
        is AppError.AIError.QuotaExceeded -> "Today's limit for questions is reached. It starts again tomorrow."
        is AppError.NetworkError.NoConnection -> "There's no internet connection."
        else -> "I couldn't get an answer. Please try again."
    }

    override fun savedAnswers(titles: List<String>) =
        if (titles.size == 1) "You have one saved answer: ${sentence(titles.first())} $HOW_TO_HEAR_IT"
        else "You have ${titles.size} saved answers. The newest are: " +
            titles.take(MAX_TITLES).joinToString(" ") { sentence(it) } + " $HOW_TO_HEAR_IT"

    override fun lastChat(title: String) = "Here's your last chat: ${sentence(title)} What would you like to know?"
    override fun topics(names: List<String>) = "You follow ${spokenList(names)}."
    override fun following(topic: String) = "You're now following $topic. It will be in your daily briefing."
    override fun unfollowed(topic: String) = "You're no longer following $topic."
    override fun wasNotFollowing(topic: String) = "You weren't following $topic."
    override fun noted(note: String) = "Noted: ${sentence(note)}"
    override fun noteDeleted(note: String) = "I deleted this note: ${sentence(note)}"
    override fun severalNotesMatch(count: Int) = "$count of your notes match. Say more of the one you mean."

    override fun notes(notes: List<String>): String {
        val count = if (notes.size == 1) "You have one note." else "You have ${notes.size} notes."
        val rest = if (notes.size > MAX_NOTES) " The others are in your library." else ""
        return "$count ${notes.take(MAX_NOTES).joinToString(" ") { sentence(it) }}$rest"
    }

    override fun knownAbout(subject: String, notes: List<String>, answers: List<Pair<String, String>>): String {
        if (notes.isEmpty() && answers.isEmpty()) return "You have no notes or saved answers about $subject."
        val fromNotes = notes.take(MAX_NOTES).map { "You noted: ${sentence(it)}" }
        val fromAnswers = answers.take(MAX_ANSWERS).map { (title, answer) -> "You saved this about ${sentence(title)} $answer" }
        return (fromNotes + fromAnswers).joinToString("\n")
    }
}

private object BengaliReplies : SpokenReplies {
    override val nothingToSave = "সেভ করার মতো কোনো উত্তর এখনো নেই।"
    override val alreadySaved = "এটা আগেই আপনার লাইব্রেরিতে আছে।"
    override val saved = "আপনার লাইব্রেরিতে সেভ করা হয়েছে।"
    override val nothingToRepeat = "আবার বলার মতো কোনো উত্তর এখনো নেই।"
    override val nothingSaved = "আপনি এখনো কোনো উত্তর সেভ করেননি। উত্তর শোনার পর বলুন: এটা সেভ করো।"
    override val savedAnswerGone = "ওই উত্তরটা আর আপনার লাইব্রেরিতে নেই।"
    override val newChat = "ঠিক আছে, নতুন চ্যাট। আপনি কী জানতে চান?"
    override val noChats = "আপনার এখনো কোনো চ্যাট নেই।"
    override val noTopics = "আপনি এখনো কোনো বিষয় ফলো করছেন না। বিষয়ের নাম বলে বলুন ফলো করো। যেমন: কোয়ান্টাম কম্পিউটিং ফলো করো।"
    override val whichTopicToFollow = "কোন বিষয়? বিষয়ের নাম বলে বলুন ফলো করো।"
    override val whichTopicToUnfollow = "কোন বিষয়? বিষয়ের নাম বলে বলুন ফলো করা বন্ধ করো।"
    override val whatToNote = "কী নোট করব? বলুন: নোট করো, তারপর আপনার নোট।"
    override val noNotes = "আপনার এখনো কোনো নোট নেই। বলুন: নোট করো, তারপর আপনার নোট।"
    override val noSuchNote = "এ বিষয়ে কোনো নোট খুঁজে পাইনি।"
    override val confirmClearingChats =
        "এতে এই ফোন ও আপনার অ্যাকাউন্ট থেকে সব চ্যাট মুছে যাবে। সেভ করা উত্তর, নোট ও বিষয়গুলো থাকবে। মুছতে হলে হ্যাঁ বলুন।"
    override val chatsCleared = "আপনার সব চ্যাট মুছে ফেলা হয়েছে।"
    override val nothingDeleted = "ঠিক আছে, কিছুই মোছা হয়নি।"
    override val voiceChanged = "ঠিক আছে, এখন থেকে আমি এভাবে বলব।"
    override val languageChanged = "ঠিক আছে, এখন থেকে বাংলায় কথা বলব।"
    override val reminderOn = "ঠিক আছে, প্রতিদিন সকালে আপনাকে ব্রিফিংয়ের কথা মনে করিয়ে দেব।"
    override val reminderOff = "ঠিক আছে, ব্রিফিংয়ের কথা আর মনে করিয়ে দেব না।"

    private const val HOW_TO_HEAR_IT = "সবচেয়ে নতুনটা শুনতে বলুন: আমার সেভ করা উত্তর শোনাও।"

    override fun noAnswer(error: AppError) = when (error) {
        is AppError.AIError.RateLimited -> "এআই মডেলগুলো এখন সীমায় পৌঁছে গেছে। কয়েক মিনিট পরে আবার চেষ্টা করুন।"
        is AppError.AIError.QuotaExceeded -> "আজকের প্রশ্নের সীমা শেষ। আগামীকাল আবার শুরু হবে।"
        is AppError.NetworkError.NoConnection -> "ইন্টারনেট সংযোগ নেই।"
        else -> "উত্তর পাওয়া যায়নি। আবার চেষ্টা করুন।"
    }

    override fun savedAnswers(titles: List<String>) = "আপনার সেভ করা উত্তর ${titles.size}টি। সবচেয়ে নতুন: " +
        titles.take(MAX_TITLES).joinToString(" ") { sentence(it, "।") } + " $HOW_TO_HEAR_IT"

    override fun lastChat(title: String) = "এটা আপনার শেষ চ্যাট: ${sentence(title, "।")} আপনি কী জানতে চান?"
    override fun topics(names: List<String>) = "আপনি ফলো করছেন: ${names.joinToString()}।"
    override fun following(topic: String) = "আপনি এখন $topic ফলো করছেন। এটা আপনার প্রতিদিনের ব্রিফিংয়ে থাকবে।"
    override fun unfollowed(topic: String) = "আপনি আর $topic ফলো করছেন না।"
    override fun wasNotFollowing(topic: String) = "আপনি $topic ফলো করছিলেন না।"
    override fun noted(note: String) = "নোট করেছি: ${sentence(note, "।")}"
    override fun noteDeleted(note: String) = "এই নোটটা মুছে দিয়েছি: ${sentence(note, "।")}"
    override fun severalNotesMatch(count: Int) = "আপনার ${count}টি নোট মিলছে। কোনটা, আরেকটু বলুন।"

    override fun notes(notes: List<String>): String {
        val rest = if (notes.size > MAX_NOTES) " বাকিগুলো আপনার লাইব্রেরিতে আছে।" else ""
        return "আপনার ${notes.size}টি নোট আছে। ${notes.take(MAX_NOTES).joinToString(" ") { sentence(it, "।") }}$rest"
    }

    override fun knownAbout(subject: String, notes: List<String>, answers: List<Pair<String, String>>): String {
        if (notes.isEmpty() && answers.isEmpty()) return "$subject নিয়ে আপনার কোনো নোট বা সেভ করা উত্তর নেই।"
        val fromNotes = notes.take(MAX_NOTES).map { "আপনার নোট: ${sentence(it, "।")}" }
        val fromAnswers = answers.take(MAX_ANSWERS).map { (title, answer) -> "আপনার সেভ করা উত্তর, ${sentence(title, "।")} $answer" }
        return (fromNotes + fromAnswers).joinToString("\n")
    }
}

private object HindiReplies : SpokenReplies {
    override val nothingToSave = "अभी सेव करने के लिए कोई जवाब नहीं है।"
    override val alreadySaved = "यह पहले से आपकी लाइब्रेरी में है।"
    override val saved = "आपकी लाइब्रेरी में सेव हो गया।"
    override val nothingToRepeat = "अभी दोहराने के लिए कोई जवाब नहीं है।"
    override val nothingSaved = "आपने अभी कोई जवाब सेव नहीं किया है। जवाब सुनने के बाद कहें: इसे सेव करो।"
    override val savedAnswerGone = "वह जवाब अब आपकी लाइब्रेरी में नहीं है।"
    override val newChat = "ठीक है, नई चैट। आप क्या जानना चाहते हैं?"
    override val noChats = "आपकी अभी कोई चैट नहीं है।"
    override val noTopics = "आप अभी कोई विषय फॉलो नहीं कर रहे हैं। विषय का नाम लेकर कहें फॉलो करो। जैसे: क्वांटम कंप्यूटिंग फॉलो करो।"
    override val whichTopicToFollow = "कौन सा विषय? विषय का नाम लेकर कहें फॉलो करो।"
    override val whichTopicToUnfollow = "कौन सा विषय? विषय का नाम लेकर कहें अनफॉलो करो।"
    override val whatToNote = "क्या नोट करूँ? कहें: नोट करो, और फिर अपना नोट।"
    override val noNotes = "आपके अभी कोई नोट नहीं हैं। कहें: नोट करो, और फिर अपना नोट।"
    override val noSuchNote = "इस बारे में कोई नोट नहीं मिला।"
    override val confirmClearingChats =
        "इससे इस फ़ोन और आपके अकाउंट से सारी चैट हट जाएँगी। सेव किए जवाब, नोट और विषय रहेंगे। हटाने के लिए हाँ कहें।"
    override val chatsCleared = "आपकी सारी चैट हटा दी गई हैं।"
    override val nothingDeleted = "ठीक है, कुछ भी नहीं हटाया गया।"
    override val voiceChanged = "ठीक है, अब से मेरी आवाज़ ऐसी रहेगी।"
    override val languageChanged = "ठीक है, अब हम हिन्दी में बात करेंगे।"
    override val reminderOn = "ठीक है, हर सुबह आपको ब्रीफिंग की याद दिलाई जाएगी।"
    override val reminderOff = "ठीक है, अब ब्रीफिंग की याद नहीं दिलाई जाएगी।"

    private const val HOW_TO_HEAR_IT = "सबसे नया सुनने के लिए कहें: मेरा सेव किया जवाब सुनाओ।"

    override fun noAnswer(error: AppError) = when (error) {
        is AppError.AIError.RateLimited -> "एआई मॉडल अभी अपनी सीमा पर हैं। कुछ मिनट बाद फिर कोशिश करें।"
        is AppError.AIError.QuotaExceeded -> "आज के सवालों की सीमा पूरी हो गई है। कल फिर शुरू होगी।"
        is AppError.NetworkError.NoConnection -> "इंटरनेट कनेक्शन नहीं है।"
        else -> "जवाब नहीं मिल पाया। फिर कोशिश करें।"
    }

    override fun savedAnswers(titles: List<String>) = "आपके सेव किए जवाब: ${titles.size}। सबसे नए: " +
        titles.take(MAX_TITLES).joinToString(" ") { sentence(it, "।") } + " $HOW_TO_HEAR_IT"

    override fun lastChat(title: String) = "यह आपकी पिछली चैट है: ${sentence(title, "।")} आप क्या जानना चाहते हैं?"
    override fun topics(names: List<String>) = "आप इन्हें फॉलो करते हैं: ${names.joinToString()}।"
    override fun following(topic: String) = "अब आप $topic फॉलो कर रहे हैं। यह आपकी रोज़ की ब्रीफिंग में रहेगा।"
    override fun unfollowed(topic: String) = "अब आप $topic फॉलो नहीं कर रहे हैं।"
    override fun wasNotFollowing(topic: String) = "आप $topic फॉलो नहीं कर रहे थे।"
    override fun noted(note: String) = "नोट कर लिया: ${sentence(note, "।")}"
    override fun noteDeleted(note: String) = "यह नोट हटा दिया: ${sentence(note, "।")}"
    override fun severalNotesMatch(count: Int) = "आपके $count नोट मिलते हैं। कौन सा, थोड़ा और बताएँ।"

    override fun notes(notes: List<String>): String {
        val rest = if (notes.size > MAX_NOTES) " बाकी आपकी लाइब्रेरी में हैं।" else ""
        return "आपके नोट: ${notes.size}। ${notes.take(MAX_NOTES).joinToString(" ") { sentence(it, "।") }}$rest"
    }

    override fun knownAbout(subject: String, notes: List<String>, answers: List<Pair<String, String>>): String {
        if (notes.isEmpty() && answers.isEmpty()) return "$subject के बारे में आपका कोई नोट या सेव किया जवाब नहीं है।"
        val fromNotes = notes.take(MAX_NOTES).map { "आपका नोट: ${sentence(it, "।")}" }
        val fromAnswers = answers.take(MAX_ANSWERS).map { (title, answer) -> "आपका सेव किया जवाब, ${sentence(title, "।")} $answer" }
        return (fromNotes + fromAnswers).joinToString("\n")
    }
}
