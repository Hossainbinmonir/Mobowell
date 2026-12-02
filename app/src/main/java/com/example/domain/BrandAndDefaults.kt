package com.example.domain

import java.util.UUID

object Brand {
    const val NAME = "DeskWell"
    const val TAGLINE = "Your Personal Desk Wellness Assistant"
    const val VERSION = "0.1.0"
    const val AUTHOR = "Md Ashik Ali"
    const val AUTHOR_LINKEDIN = "https://www.linkedin.com/in/mdashikali/"
    const val REPOSITORY = "https://github.com/tlakib/deskwell"
    const val LICENSE = "MIT"
    const val DISCLAIMER =
        "DeskWell is a general wellness and habit-support tool. It does not diagnose, treat or prevent any medical condition. Personalise the reminders to your needs and follow professional advice where relevant."
}

data class CategoryMeta(
    val label: String,
    val title: String,
)

val CATEGORY_META: Map<Category, CategoryMeta> = mapOf(
    Category.WATER to CategoryMeta("Water", "Time for some water"),
    Category.STAND to CategoryMeta("Stand up", "Time to stand up"),
    Category.WALK to CategoryMeta("Walk / Move", "Time to move"),
    Category.EYES to CategoryMeta("Eye rest", "Rest your eyes"),
    Category.STRETCH to CategoryMeta("Stretching", "Gentle stretch"),
    Category.POSTURE to CategoryMeta("Posture check", "Posture check"),
    Category.BREATHING to CategoryMeta("Breathing", "Take a breath"),
    Category.REST to CategoryMeta("Short rest", "Short break"),
    Category.MEAL to CategoryMeta("Meal break", "Meal time"),
    Category.CUSTOM to CategoryMeta("Custom", "Reminder"),
)

private val TEMPLATE_SEEDS: List<Triple<Category, Language, String>> = listOf(
    Triple(Category.WALK, Language.EN, "Time to move. Please stand up and take a gentle two-minute walk."),
    Triple(Category.STAND, Language.EN, "You've been sitting for a while. Stand up and change your position for a moment."),
    Triple(Category.WATER, Language.EN, "Take a moment to drink some water if you need it."),
    Triple(Category.EYES, Language.EN, "Look away from the screen and focus on something in the distance for 20 seconds."),
    Triple(Category.STRETCH, Language.EN, "Give your shoulders and wrists a gentle stretch. Stop if anything hurts."),
    Triple(Category.REST, Language.EN, "You have been working for a while. Take a short break."),
    Triple(Category.POSTURE, Language.EN, "Quick posture check: relax your shoulders, feet flat, screen at eye level."),
    Triple(Category.BREATHING, Language.EN, "Breathe in slowly for four counts, hold for four, and breathe out for six. Repeat a few times."),
    Triple(Category.MEAL, Language.EN, "It's time for a proper meal break. Step away from the desk and enjoy it."),
    Triple(Category.CUSTOM, Language.EN, "This is your DeskWell reminder."),
    Triple(Category.WALK, Language.BN, "অনেকক্ষণ ধরে বসে কাজ করছেন। এবার একটু উঠে দাঁড়ান এবং দুই মিনিট হাঁটাচলা করুন।"),
    Triple(Category.STAND, Language.BN, "অনেকক্ষণ বসে আছেন। একটু উঠে দাঁড়ান।"),
    Triple(Category.WATER, Language.BN, "একটু বিরতি নিন। আপনার সুবিধামতো কিছু পানি পান করে নিন।"),
    Triple(Category.EYES, Language.BN, "স্ক্রিন থেকে চোখ সরিয়ে দূরের কোনো কিছুর দিকে ২০ সেকেন্ড তাকিয়ে থাকুন।"),
    Triple(Category.STRETCH, Language.BN, "চলুন, একটু হালকা স্ট্রেচিং করি। ব্যথা লাগলে থেমে যান।"),
    Triple(Category.REST, Language.BN, "কাজের মাঝখানে ছোট বিরতি নেওয়া ভালো। কয়েক মিনিট বিশ্রাম নিন।"),
    Triple(Category.POSTURE, Language.BN, "একটু সোজা হয়ে বসুন, কাঁধ শিথিল রাখুন।"),
    Triple(Category.BREATHING, Language.BN, "ধীরে ধীরে গভীর শ্বাস নিন, তারপর আস্তে আস্তে ছাড়ুন।"),
    Triple(Category.MEAL, Language.BN, "খাবারের সময় হয়েছে। ডেস্ক থেকে উঠে আরাম করে খেয়ে নিন।"),
    Triple(Category.CUSTOM, Language.BN, "এটি আপনার DeskWell রিমাইন্ডার।"),
    Triple(Category.WALK, Language.DE, "Zeit, sich kurz zu bewegen. Steh bitte auf und geh ein paar Minuten."),
    Triple(Category.STAND, Language.DE, "Du sitzt schon eine Weile. Steh kurz auf und ändere deine Haltung."),
    Triple(Category.WATER, Language.DE, "Mach eine kurze Pause und trink etwas Wasser, wenn du möchtest."),
    Triple(Category.EYES, Language.DE, "Schau vom Bildschirm weg und richte deinen Blick für 20 Sekunden in die Ferne."),
    Triple(Category.STRETCH, Language.DE, "Dehne sanft Schultern und Handgelenke. Hör auf, wenn etwas weh tut."),
    Triple(Category.REST, Language.DE, "Du arbeitest schon eine Weile. Gönn dir eine kurze Pause."),
    Triple(Category.POSTURE, Language.DE, "Haltungscheck: Schultern locker, Füße auf den Boden, Bildschirm auf Augenhöhe."),
    Triple(Category.BREATHING, Language.DE, "Atme langsam vier Sekunden ein, halte kurz und atme sechs Sekunden aus."),
    Triple(Category.MEAL, Language.DE, "Zeit für eine richtige Essenspause. Geh kurz weg vom Schreibtisch."),
    Triple(Category.CUSTOM, Language.DE, "Das ist deine DeskWell-Erinnerung."),
)

fun newUuid(): String = UUID.randomUUID().toString()

fun defaultTemplates(): List<MessageTemplate> = TEMPLATE_SEEDS.mapIndexed { i, (cat, lang, text) ->
    MessageTemplate(
        id = "tpl-${cat.wire}-${lang.name.lowercase()}-$i",
        category = cat,
        language = lang,
        text = text,
        order = i,
        builtIn = true,
    )
}

fun defaultSettings(now: String): Settings = Settings(
    profiles = listOf(
        WorkProfile(
            id = "office",
            name = "Office Work",
            days = listOf(1, 2, 3, 4, 5),
            start = "09:00",
            end = "18:00",
            breaks = listOf(BreakWindow(name = "Lunch", start = "13:00", end = "14:00")),
        ),
        WorkProfile(
            id = "study",
            name = "Study",
            days = listOf(1, 2, 3, 4, 5, 6, 7),
            start = "08:00",
            end = "22:00",
        ),
        WorkProfile(
            id = "personal",
            name = "Personal",
            days = listOf(6, 7),
            start = "10:00",
            end = "20:00",
        ),
        WorkProfile(
            id = "night",
            name = "Night Shift",
            days = listOf(1, 2, 3, 4, 5),
            start = "22:00",
            end = "06:00",
        ),
    ),
    quietHours = listOf(
        QuietHours(
            id = "night",
            enabled = true,
            start = "22:30",
            end = "07:00",
            days = listOf(1, 2, 3, 4, 5, 6, 7),
        ),
    ),
    voiceProfiles = listOf(
        VoiceProfile(
            id = "default",
            name = "System default",
            language = Language.EN,
            voiceName = null,
            provider = "system",
            rate = 1f,
            pitch = 1f,
            volume = 1f,
        ),
    ),
    defaultVoiceProfileId = "default",
    updatedAt = now,
)

fun newReminder(
    now: String,
    id: String = newUuid(),
    name: String,
    category: Category,
    schedule: Schedule = Schedule(intervalMinutes = 60),
    delivery: DeliveryMode = DeliveryMode.POPUP_VOICE,
    enabled: Boolean = true,
    priority: Priority = Priority.NORMAL,
    group: Boolean = true,
): Reminder = Reminder(
    id = id,
    name = name,
    category = category,
    enabled = enabled,
    schedule = schedule,
    delivery = delivery,
    priority = priority,
    group = group,
    createdAt = now,
    updatedAt = now,
)

fun defaultReminders(now: String): List<Reminder> = listOf(
    newReminder(
        now = now,
        id = "builtin-eyes",
        name = "Eye rest (20-20-20)",
        category = Category.EYES,
        schedule = Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 20),
        delivery = DeliveryMode.POPUP,
    ),
    newReminder(
        now = now,
        id = "builtin-stand",
        name = "Stand & move",
        category = Category.WALK,
        schedule = Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 30),
    ),
    newReminder(
        now = now,
        id = "builtin-stretch",
        name = "Stretch",
        category = Category.STRETCH,
        schedule = Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 50),
    ),
    newReminder(
        now = now,
        id = "builtin-water",
        name = "Water",
        category = Category.WATER,
        schedule = Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 60),
    ),
    newReminder(
        now = now,
        id = "builtin-posture",
        name = "Posture check",
        category = Category.POSTURE,
        schedule = Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 45),
        delivery = DeliveryMode.POPUP,
        enabled = false,
    ),
    newReminder(
        now = now,
        id = "builtin-breathing",
        name = "Breathing break",
        category = Category.BREATHING,
        schedule = Schedule(type = ScheduleType.INTERVAL, intervalMinutes = 90),
        enabled = false,
    ),
    newReminder(
        now = now,
        id = "builtin-meal",
        name = "Lunch break",
        category = Category.MEAL,
        priority = Priority.IMPORTANT,
        group = false,
        schedule = Schedule(
            type = ScheduleType.DAILY,
            intervalMinutes = 60,
            times = listOf("13:00"),
            useWorkHours = false,
        ),
    ),
)
