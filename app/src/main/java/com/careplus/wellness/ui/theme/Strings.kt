package com.careplus.wellness.ui.theme

import com.careplus.wellness.data.AppLanguage

data class CareStrings(
    val home: String,
    val medicines: String,
    val yoga: String,
    val wellness: String,
    val settings: String,
    val addPrescription: String,
    val manageRx: String,
    val todaysMedicines: String,
    val tapIfTaken: String,
    val takenAt: String,
    val paused: String,
    val active: String,
    val waterToday: String,
    val stepsToday: String,
    val startYoga: String,
    val scanCamera: String,
    val scanGallery: String
)

fun stringsFor(lang: AppLanguage): CareStrings {
    return when (lang) {
        AppLanguage.EN -> CareStrings(
            home = "Home",
            medicines = "Rx",
            yoga = "Yoga",
            wellness = "Vitals",
            settings = "Settings",
            addPrescription = "Add Prescription",
            manageRx = "Pause / Remove",
            todaysMedicines = "Today's Medicines",
            tapIfTaken = "Tap if Taken",
            takenAt = "Taken at",
            paused = "Paused",
            active = "Active",
            waterToday = "Water Today",
            stepsToday = "Steps Today",
            startYoga = "Start Yoga",
            scanCamera = "Scan Strip / Bottle",
            scanGallery = "Pick Photo"
        )
        AppLanguage.HI -> CareStrings(
            home = "होम",
            medicines = "दवाइयाँ",
            yoga = "योग",
            wellness = "स्वास्थ्य",
            settings = "सेटिंग्स",
            addPrescription = "दवाई जोड़ें",
            manageRx = "रोकें / हटाएँ",
            todaysMedicines = "आज की दवाइयाँ",
            tapIfTaken = "ले ली है (टैप करें)",
            takenAt = "ली गई:",
            paused = "रुकी हुई",
            active = "सक्रिय",
            waterToday = "आज का पानी",
            stepsToday = "आज के कदम",
            startYoga = "योग शुरू करें",
            scanCamera = "कैमरे से स्कैन करें",
            scanGallery = "गैलरी से चुनें"
        )
    }
}
