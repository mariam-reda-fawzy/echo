package com.example.model

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Doorbell
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.ui.theme.ApplianceAlarmColor
import com.example.ui.theme.BabyCryingColor
import com.example.ui.theme.DogBarkingColor
import com.example.ui.theme.DoorbellColor
import com.example.ui.theme.ShoutingColor
import com.example.ui.theme.SmokeAlarmColor

enum class SoundCategory(
    val id: String,
    val displayName: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val alertTitleRes: Int,
    @StringRes val alertMessageRes: Int,
    @StringRes val detectedBannerMessageRes: Int,
    val icon: ImageVector,
    val accentColor: Color,
    val isHighPriority: Boolean,
    val yamnetLabels: Set<String>,
    val vibrationTimings: LongArray,
    val vibrationAmplitudes: IntArray
) {
    DOORBELL(
        id = "doorbell",
        displayName = "Doorbell",
        nameRes = R.string.sound_doorbell_name,
        descriptionRes = R.string.sound_doorbell_desc,
        alertTitleRes = R.string.sound_doorbell_alert_title,
        alertMessageRes = R.string.sound_doorbell_alert_msg,
        detectedBannerMessageRes = R.string.sound_doorbell_detected_banner,
        icon = Icons.Rounded.Doorbell,
        accentColor = DoorbellColor,
        isHighPriority = false,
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
        nameRes = R.string.sound_smoke_alarm_name,
        descriptionRes = R.string.sound_smoke_alarm_desc,
        alertTitleRes = R.string.sound_smoke_alarm_alert_title,
        alertMessageRes = R.string.sound_smoke_alarm_alert_msg,
        detectedBannerMessageRes = R.string.sound_smoke_alarm_detected_banner,
        icon = Icons.Rounded.LocalFireDepartment,
        accentColor = SmokeAlarmColor,
        isHighPriority = true,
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
        nameRes = R.string.sound_baby_crying_name,
        descriptionRes = R.string.sound_baby_crying_desc,
        alertTitleRes = R.string.sound_baby_crying_alert_title,
        alertMessageRes = R.string.sound_baby_crying_alert_msg,
        detectedBannerMessageRes = R.string.sound_baby_crying_detected_banner,
        icon = Icons.Rounded.ChildCare,
        accentColor = BabyCryingColor,
        isHighPriority = true,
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
        displayName = "Someone Calling",
        nameRes = R.string.sound_calling_name,
        descriptionRes = R.string.sound_calling_desc,
        alertTitleRes = R.string.sound_calling_alert_title,
        alertMessageRes = R.string.sound_calling_alert_msg,
        detectedBannerMessageRes = R.string.sound_calling_detected_banner,
        icon = Icons.Rounded.Campaign,
        accentColor = ShoutingColor,
        isHighPriority = true,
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
        nameRes = R.string.sound_dog_barking_name,
        descriptionRes = R.string.sound_dog_barking_desc,
        alertTitleRes = R.string.sound_dog_barking_alert_title,
        alertMessageRes = R.string.sound_dog_barking_alert_msg,
        detectedBannerMessageRes = R.string.sound_dog_barking_detected_banner,
        icon = Icons.Rounded.Pets,
        accentColor = DogBarkingColor,
        isHighPriority = false,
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
        displayName = "Appliance Beep",
        nameRes = R.string.sound_appliance_name,
        descriptionRes = R.string.sound_appliance_desc,
        alertTitleRes = R.string.sound_appliance_alert_title,
        alertMessageRes = R.string.sound_appliance_alert_msg,
        detectedBannerMessageRes = R.string.sound_appliance_detected_banner,
        icon = Icons.Rounded.Kitchen,
        accentColor = ApplianceAlarmColor,
        isHighPriority = false,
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
