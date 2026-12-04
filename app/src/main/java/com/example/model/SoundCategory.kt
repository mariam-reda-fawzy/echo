package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Doorbell
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.ApplianceAlarmColor
import com.example.ui.theme.BabyCryingColor
import com.example.ui.theme.DogBarkingColor
import com.example.ui.theme.DoorbellColor
import com.example.ui.theme.ShoutingColor
import com.example.ui.theme.SmokeAlarmColor

enum class YamnetSupportLevel {
    FULL,
    PARTIAL
}

enum class SoundCategory(
    val id: String,
    val displayName: String,
    val shortDescription: String,
    val alertTitle: String,
    val alertMessage: String,
    val icon: ImageVector,
    val accentColor: Color,
    val isHighPriority: Boolean,
    val supportLevel: YamnetSupportLevel,
    val supportSummary: String,
    val limitationDetails: String,
    val yamnetLabels: Set<String>,
    val vibrationTimings: LongArray,
    val vibrationAmplitudes: IntArray
) {
    DOORBELL(
        id = "doorbell",
        displayName = "Doorbell",
        shortDescription = "Doorbell chimes, ding-dong rings, and mechanical bells.",
        alertTitle = "DOORBELL DETECTED",
        alertMessage = "A doorbell chime has been recognized nearby.",
        icon = Icons.Rounded.Doorbell,
        accentColor = DoorbellColor,
        isHighPriority = false,
        supportLevel = YamnetSupportLevel.FULL,
        supportSummary = "Direct YAMNet class support",
        limitationDetails = "YAMNet directly includes 'Doorbell' and 'Ding-dong' AudioSet classes. Smart video doorbells playing custom musical melodies may require custom sound training.",
        yamnetLabels = setOf(
            "Doorbell",
            "Ding-dong",
            "Bell",
            "Chime",
            "Tubular bells"
        ),
        vibrationTimings = longArrayOf(0, 220, 120, 220),
        vibrationAmplitudes = intArrayOf(0, 220, 0, 255)
    ),

    SMOKE_ALARM(
        id = "smoke_alarm",
        displayName = "Smoke Alarm",
        shortDescription = "High-pitched smoke detectors, fire alarms, and safety sirens.",
        alertTitle = "SMOKE ALARM DETECTED",
        alertMessage = "A smoke alarm sound has been recognized.",
        icon = Icons.Rounded.LocalFireDepartment,
        accentColor = SmokeAlarmColor,
        isHighPriority = true,
        supportLevel = YamnetSupportLevel.FULL,
        supportSummary = "Direct YAMNet class support",
        limitationDetails = "YAMNet includes dedicated 'Smoke detector, smoke alarm' and 'Fire alarm' classes. Always keep certified strobe or bed-shaker fire alarms installed for life safety.",
        yamnetLabels = setOf(
            "Smoke detector, smoke alarm",
            "Fire alarm",
            "Alarm",
            "Siren",
            "Civil defense siren",
            "Emergency vehicle"
        ),
        vibrationTimings = longArrayOf(0, 350, 110, 350, 110, 450),
        vibrationAmplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
    ),

    BABY_CRYING(
        id = "baby_crying",
        displayName = "Baby Crying",
        shortDescription = "Infant crying, sobbing, and distressed baby vocalizations.",
        alertTitle = "BABY CRYING DETECTED",
        alertMessage = "A baby crying sound has been recognized.",
        icon = Icons.Rounded.ChildCare,
        accentColor = BabyCryingColor,
        isHighPriority = true,
        supportLevel = YamnetSupportLevel.FULL,
        supportSummary = "Direct YAMNet class support",
        limitationDetails = "YAMNet includes dedicated 'Baby cry, infant cry' and 'Crying, sobbing' classes trained on AudioSet.",
        yamnetLabels = setOf(
            "Baby cry, infant cry",
            "Crying, sobbing",
            "Wail, moan",
            "Whimper"
        ),
        vibrationTimings = longArrayOf(0, 280, 140, 280, 140, 280),
        vibrationAmplitudes = intArrayOf(0, 210, 0, 230, 0, 255)
    ),

    CALLING_SHOUTING(
        id = "calling_shouting",
        displayName = "Someone Calling or Shouting",
        shortDescription = "Loud shouting, yelling, or screaming to get your attention.",
        alertTitle = "SHOUTING DETECTED",
        alertMessage = "Someone shouting or yelling loudly has been recognized.",
        icon = Icons.Rounded.Campaign,
        accentColor = ShoutingColor,
        isHighPriority = true,
        supportLevel = YamnetSupportLevel.PARTIAL,
        supportSummary = "Shouting only — custom model needed for names",
        limitationDetails = "YAMNet reliably detects loud 'Shout', 'Yell', and 'Screaming', but it does NOT understand speech or recognize your name being called at normal volume. Detecting a spoken name requires an additional on-device wake-word or keyword-spotting speech model.",
        yamnetLabels = setOf(
            "Shout",
            "Yell",
            "Screaming",
            "Bellow",
            "Battle cry",
            "Whoop",
            "Children shouting"
        ),
        vibrationTimings = longArrayOf(0, 260, 100, 180, 100, 260),
        vibrationAmplitudes = intArrayOf(0, 255, 0, 200, 0, 255)
    ),

    DOG_BARKING(
        id = "dog_barking",
        displayName = "Dog Barking",
        shortDescription = "Dog barks, yips, growling, and howling nearby.",
        alertTitle = "DOG BARKING DETECTED",
        alertMessage = "A dog barking sound has been recognized nearby.",
        icon = Icons.Rounded.Pets,
        accentColor = DogBarkingColor,
        isHighPriority = false,
        supportLevel = YamnetSupportLevel.FULL,
        supportSummary = "Direct YAMNet class support",
        limitationDetails = "YAMNet includes dedicated 'Bark', 'Dog', 'Yip', 'Bow-wow', and 'Howl' AudioSet classes.",
        yamnetLabels = setOf(
            "Bark",
            "Dog",
            "Yip",
            "Howl",
            "Bow-wow",
            "Growling",
            "Whimper (dog)"
        ),
        vibrationTimings = longArrayOf(0, 180, 100, 180),
        vibrationAmplitudes = intArrayOf(0, 200, 0, 220)
    ),

    APPLIANCE_ALARM(
        id = "appliance_alarm",
        displayName = "Appliance Alarm",
        shortDescription = "Kitchen timers, microwave beeps, buzzers, and alarm clocks.",
        alertTitle = "APPLIANCE ALARM DETECTED",
        alertMessage = "An appliance beep or timer alarm has been recognized.",
        icon = Icons.Rounded.Kitchen,
        accentColor = ApplianceAlarmColor,
        isHighPriority = false,
        supportLevel = YamnetSupportLevel.PARTIAL,
        supportSummary = "Generic beeps only — custom training recommended",
        limitationDetails = "YAMNet lacks specific classes for modern appliance melodies (e.g., washing machine jingles or fridge chimes). SoundAware maps generic 'Beep, bleep', 'Buzzer', 'Alarm clock', and 'Microwave oven' classes. Reliable recognition of brand-specific appliance chimes requires custom fine-tuning on recordings of your appliances.",
        yamnetLabels = setOf(
            "Alarm clock",
            "Beep, bleep",
            "Buzzer",
            "Microwave oven",
            "Telephone bell ringing",
            "Ringtone",
            "Electronic tuner"
        ),
        vibrationTimings = longArrayOf(0, 150, 90, 150, 90, 150),
        vibrationAmplitudes = intArrayOf(0, 190, 0, 210, 0, 230)
    );

    companion object {
        val defaultEnabledIds: Set<String> = entries.map { it.id }.toSet()

        fun fromId(id: String): SoundCategory? = entries.firstOrNull { it.id == id }

        /**
         * Maps a YAMNet AudioSet label to a matching SoundCategory, restricted to [enabledCategoryIds].
         */
        fun matchYamnetLabel(
            label: String,
            enabledCategoryIds: Set<String>
        ): SoundCategory? {
            val normalized = label.trim()
            return entries.firstOrNull { category ->
                category.id in enabledCategoryIds &&
                    category.yamnetLabels.any { it.equals(normalized, ignoreCase = true) }
            }
        }
    }
}
