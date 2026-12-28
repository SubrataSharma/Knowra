package com.knowra.feature.chat.presentation

import com.knowra.core.common.model.VoiceLanguage
import java.text.Normalizer

/** A phrase and the command it means. The command gets the first part in plain brackets, or null if there is none. */
internal class VoiceRule(pattern: String, private val command: (String?) -> VoiceCommand) {
    private val regex = Regex(normalize(pattern))

    fun match(text: String): VoiceCommand? =
        regex.matchEntire(text)?.let { match -> command(match.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.trim()) }
}

/** Bengali and Hindi letters with dots can be written in two ways. */
internal fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

private fun languageNamed(name: String?): VoiceLanguage = when (name) {
    "বাংলা", "বাংলায়", "बंगाली", "बांग्ला" -> VoiceLanguage.BENGALI
    "হিন্দি", "হিন্দিতে", "हिंदी", "हिन्दी" -> VoiceLanguage.HINDI
    else -> VoiceLanguage.ENGLISH
}

// In both languages the topic or note often comes before the verb, so the general phrases stand last.

internal val BENGALI_RULES = listOf(
    VoiceRule("(?:এটা|এটি|উত্তরটা|এই উত্তরটা) (?:সেভ|সেইভ|সংরক্ষণ) (?:করো|করুন|কর|করে রাখো|করে রাখুন)") { VoiceCommand.SaveAnswer },
    VoiceRule("আবার (?:বলো|বলুন|বল|শোনাও)") { VoiceCommand.RepeatAnswer },
    VoiceRule("(?:আমার |আজকের )*ব্রিফিং(?:টা)? (?:শোনাও|শোনান|চালাও|বলো|পড়ো|পড়ুন)") { VoiceCommand.PlayBriefing },
    VoiceRule("আমি (?:কী কী|কি কি|কোন কোন)(?: বিষয়| টপিক)? (?:ফলো|অনুসরণ) (?:করি|করছি)") { VoiceCommand.ListTopics },
    VoiceRule("আমি (?:কী|কি)(?: কী| কি)? (?:সেভ|সংরক্ষণ) করেছি") { VoiceCommand.ListSavedAnswers },
    VoiceRule("আমার (?:শেষ )?সেভ করা উত্তর(?:টা)? (?:শোনাও|শোনান|পড়ো|পড়ুন)") { VoiceCommand.ReadSavedAnswer },
    VoiceRule("(?:আমার )?(?:শেষ|আগের) (?:চ্যাট|আলোচনা)(?:টা)? (?:খোলো|খুলুন|চালিয়ে যাও|শুরু করো)") { VoiceCommand.ContinueLastChat },
    VoiceRule("নতুন (?:চ্যাট|আলোচনা)(?: শুরু করো| শুরু করুন)?") { VoiceCommand.NewChat },
    VoiceRule("থামো|থামুন|বন্ধ করো|বন্ধ করুন|বিদায়|ধন্যবাদ|আর না") { VoiceCommand.End },
    VoiceRule("আমার (?:সব )?নোট(?:গুলো|গুলি)? (?:শোনাও|শোনান|পড়ো|পড়ুন|দেখাও)") { VoiceCommand.ListNotes },
    VoiceRule("(?:আমার )?শেষ নোট(?:টা)? (?:মুছে দাও|মুছে ফেলো|মুছুন|ডিলিট করো)") { VoiceCommand.DeleteLastNote },
    VoiceRule("(?:আমার )?(?:সব|সমস্ত) চ্যাট (?:মুছে দাও|মুছে ফেলো|মুছুন|ডিলিট করো)") { VoiceCommand.ClearChats },
    VoiceRule("(?:আরও |আরো |একটু )*(?:ধীরে|আস্তে)(?: ধীরে| আস্তে)? (?:বলো|বলুন)") { VoiceCommand.ChangeSpeed(faster = false) },
    VoiceRule("(?:আরও |আরো |একটু )*(?:দ্রুত|তাড়াতাড়ি) (?:বলো|বলুন)") { VoiceCommand.ChangeSpeed(faster = true) },
    VoiceRule("(বাংলায়|বাংলা|ইংরেজিতে|ইংলিশে|হিন্দিতে)(?: কথা)? (?:বলো|বলুন)") { VoiceCommand.ChangeLanguage(languageNamed(it)) },
    VoiceRule("(?:প্রতিদিন|রোজ)(?: সকালে)? (?:আমাকে |আমার )?ব্রিফিং(?:য়ের কথা)? (?:মনে করিয়ে দাও|মনে করিয়ে দিন|পাঠাও)") { VoiceCommand.SetBriefingReminder(true) },
    VoiceRule("ব্রিফিং(?:য়ের)? (?:রিমাইন্ডার|নোটিফিকেশন) বন্ধ (?:করো|করুন)") { VoiceCommand.SetBriefingReminder(false) },
    VoiceRule("(এখন থেকে .+)") { VoiceCommand.AddNote(it) },
    VoiceRule("(?:নোট (?:করো|করুন|নাও|নিন|লেখো)|মনে (?:রাখো|রাখুন|রেখো))(?: যে)?[:,]?(?: (.+))?") { VoiceCommand.AddNote(it) },
    VoiceRule("(.+?) (?:সম্পর্কে|নিয়ে) আমি (?:কী|কি) জানি") { VoiceCommand.FindInLibrary(it.orEmpty()) },
    VoiceRule("(.+?) ভুলে (?:যাও|যান)") { VoiceCommand.DeleteNote(it.orEmpty()) },
    VoiceRule("(.+?) (?:ফলো|অনুসরণ) করা (?:বন্ধ করো|বন্ধ করুন|থামাও)") { VoiceCommand.Unfollow(it) },
    VoiceRule("(.+?) (?:ফলো|অনুসরণ) (?:করো|করুন)") { VoiceCommand.Follow(it) }
)

internal val HINDI_RULES = listOf(
    VoiceRule("(?:इसे|ये|यह|यह जवाब|इस जवाब को) (?:सेव (?:करो|करें|कर दो|कर लो|कीजिए)|सहेजो|सहेजें)") { VoiceCommand.SaveAnswer },
    VoiceRule("(?:फिर से|दोबारा) (?:बोलो|बोलें|बोलिए|बताओ|कहो|सुनाओ)") { VoiceCommand.RepeatAnswer },
    VoiceRule("(?:मेरी |आज की )*ब्रीफ़?िंग (?:सुनाओ|सुनाइए|सुनाएं|सुनाएँ|चलाओ|बताओ)") { VoiceCommand.PlayBriefing },
    VoiceRule("मैं (?:क्या क्या|क्या|कौन से विषय|किन विषयों को) फ़?ॉलो कर(?:ता|ती) ह[ूु][ंँ]") { VoiceCommand.ListTopics },
    VoiceRule("मैंने (?:क्या क्या|क्या) सेव किया(?: है)?") { VoiceCommand.ListSavedAnswers },
    VoiceRule("मेरा (?:आखिरी )?सेव किया(?: हुआ)? जवाब (?:सुनाओ|सुनाइए|पढ़ो|पढ़ें)") { VoiceCommand.ReadSavedAnswer },
    VoiceRule("(?:मेरी )?(?:पिछली|आख़?िरी) (?:चैट|बातचीत) (?:खोलो|खोलें|जारी रखो|जारी रखें)") { VoiceCommand.ContinueLastChat },
    VoiceRule("नई (?:चैट|बातचीत)(?: शुरू करो| शुरू करें)?") { VoiceCommand.NewChat },
    VoiceRule("रुको|रुकिए|बस|बंद करो|बंद करें|अलविदा|धन्यवाद|शुक्रिया") { VoiceCommand.End },
    VoiceRule("मेरे (?:सारे |सभी )?नोट्?स? (?:सुनाओ|सुनाइए|पढ़ो|पढ़ें|दिखाओ)") { VoiceCommand.ListNotes },
    VoiceRule("(?:मेरा )?(?:आख़?िरी|पिछला) नोट (?:हटाओ|हटा दो|हटाएं|हटाएँ|मिटाओ|डिलीट करो)") { VoiceCommand.DeleteLastNote },
    VoiceRule("(?:मेरी )?(?:सारी|सभी|सब) चैट (?:हटाओ|हटा दो|हटाएं|हटाएँ|मिटाओ|डिलीट करो)") { VoiceCommand.ClearChats },
    VoiceRule("(?:थोड़ा |और )*(?:धीरे|धीमे)(?: धीरे)? (?:बोलो|बोलें|बोलिए)") { VoiceCommand.ChangeSpeed(faster = false) },
    VoiceRule("(?:थोड़ा |और )*(?:तेज़?|जल्दी) (?:बोलो|बोलें|बोलिए)") { VoiceCommand.ChangeSpeed(faster = true) },
    VoiceRule("(हिंदी|हिन्दी|अंग्रेज़?ी|इंग्लिश|बंगाली|बांग्ला) में (?:बोलो|बोलें|बोलिए|बात करो|बात करें)") { VoiceCommand.ChangeLanguage(languageNamed(it)) },
    VoiceRule("(?:हर सुबह|हर रोज़?|रोज़?)(?: मुझे)? (?:मेरी )?ब्रीफिंग(?: की)? (?:याद दिलाओ|याद दिलाएं|भेजो)") { VoiceCommand.SetBriefingReminder(true) },
    VoiceRule("ब्रीफिंग (?:रिमाइंडर|नोटिफिकेशन) बंद (?:करो|करें)") { VoiceCommand.SetBriefingReminder(false) },
    VoiceRule("(अब से .+)") { VoiceCommand.AddNote(it) },
    VoiceRule("(?:नोट (?:करो|करें|कर लो|लिखो)|याद (?:रखो|रखें|रखना))(?: कि)?[:,]?(?: (.+))?") { VoiceCommand.AddNote(it) },
    VoiceRule("(?:मैं |मुझे )?(.+?) के बारे में (?:मैं |मुझे )?क्या (?:जानता ह[ूु][ंँ]|जानती ह[ूु][ंँ]|पता है)") { VoiceCommand.FindInLibrary(it.orEmpty()) },
    VoiceRule("(.+?) भूल जाओ") { VoiceCommand.DeleteNote(it.orEmpty()) },
    VoiceRule("(.+?)(?: को)? (?:फ़?ॉलो करना बंद|अनफ़?ॉलो) (?:करो|करें)") { VoiceCommand.Unfollow(it) },
    VoiceRule("(.+?)(?: को)? फ़?ॉलो (?:करो|करें|कीजिए)") { VoiceCommand.Follow(it) }
)
