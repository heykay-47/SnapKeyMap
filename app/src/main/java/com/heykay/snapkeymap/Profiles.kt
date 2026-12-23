package com.heykay.snapkeymap

import androidx.annotation.StringRes
import java.time.ZonedDateTime
import java.time.temporal.ChronoField
import java.time.temporal.TemporalAccessor

/** The local clock time a [ProfileSchedule] is compared with. */
internal val TemporalAccessor.minuteOfDay: Int get() = get(ChronoField.MINUTE_OF_DAY)

/** The Profile whose Actions run at [minuteOfDay]: the scheduled one while its schedule applies, otherwise the active one. */
internal fun Config.profileInUse(minuteOfDay: Int): Profile = scheduledProfile(minuteOfDay) ?: activeProfile

/** The Profile after the active one, in the order of the list and then from the start. With one Profile, that one. */
internal fun Config.nextProfile(): Profile =
    profiles[(profiles.indexOfFirst { it.id == activeProfileId } + 1) % profiles.size]

/** When [profileInUse] gives another Profile, or null if it won't until the user changes something. */
internal fun Config.nextProfileChange(now: ZonedDateTime): ZonedDateTime? =
    schedule?.takeIf { it.enabled && it.profileId != activeProfileId }?.nextChange(now)

/**
 * When the schedule next starts or ends, or null if it applies all day. A press reads the clock, so this follows the
 * clock too: a time that daylight saving skips never comes, and one that it repeats comes twice.
 */
internal fun ProfileSchedule.nextChange(now: ZonedDateTime): ZonedDateTime? {
    if (startMinute == endMinute) return null
    val rules = now.zone.rules
    val startsAndEnds = (0L..3L).flatMap { day ->
        listOf(startMinute, endMinute).flatMap { minute ->
            val local = now.toLocalDate().plusDays(day).atStartOfDay().plusMinutes(minute.toLong())
            rules.getValidOffsets(local).map { local.toInstant(it) }
        }
    }
    val clockShift = rules.nextTransition(now.toInstant())?.instant
    val applies = includes(now.minuteOfDay)
    return (startsAndEnds + listOfNotNull(clockShift)).sorted().map { it.atZone(now.zone) }
        .firstOrNull { it.isAfter(now) && includes(it.minuteOfDay) != applies }
}

/** Does nothing for a Profile that doesn't exist. */
internal fun Config.withActiveProfile(id: String): Config =
    if (profiles.any { it.id == id }) copy(activeProfileId = id) else this

/** Adds a copy of the active Profile, unless there are [MAX_PROFILES] already. The active Profile stays active. */
internal fun Config.withNewProfile(id: String, name: String): Config =
    if (profiles.size >= MAX_PROFILES) this
    else copy(profiles = profiles + Profile(id, cleanProfileName(name), actions))

internal fun Config.withProfileName(id: String, name: String): Config =
    copy(profiles = profiles.map { if (it.id == id) it.copy(name = cleanProfileName(name)) else it })

/** The Profile that is active once [id] is deleted, or null if it is the last one and has to stay. */
internal fun Config.activeAfterDeleting(id: String): Profile? {
    val left = profiles.filter { it.id != id }
    return left.firstOrNull { it.id == activeProfileId } ?: left.firstOrNull()
}

/** Deletes a Profile and a schedule for it. The last Profile stays. */
internal fun Config.withoutProfile(id: String): Config {
    val active = activeAfterDeleting(id) ?: return this
    return copy(profiles = profiles.filter { it.id != id }, activeProfileId = active.id).withValidProfiles()
}

/** [gesture]'s Action if it is the same in every Profile. Null means that it depends on the Profile in use. */
internal fun Config.sameInEveryProfile(gesture: Gesture): SnapAction? =
    profiles.map { it.actions[gesture] ?: SnapAction.NoAction }.distinct().singleOrNull()

/** What is wrong with [text] as the name of the Profile [id], or of a new one, or null. */
@StringRes
internal fun Config.profileNameError(text: String, id: String? = null): Int? {
    val name = text.filterNot(Char::isISOControl).trim()
    return when {
        name.length > MAX_PROFILE_NAME_LENGTH -> R.string.profile_name_too_long
        profiles.any { it.id != id && it.name.equals(name, ignoreCase = true) } -> R.string.profile_name_taken
        else -> null
    }
}

/** Turning the schedule off keeps its Profile and times. The first time, it offers the nights and another Profile. */
internal fun Config.withScheduleOn(on: Boolean): Config =
    copy(schedule = (schedule ?: ProfileSchedule(nextProfile().id, 22 * 60, 7 * 60)).copy(enabled = on))

/** Such as "Night, 22:00 to 07:00". [time] formats a minute of the day the way the phone does. */
internal fun Config.scheduleSummary(texts: Texts, time: (Int) -> String): String {
    val on = schedule?.takeIf { it.enabled } ?: return texts.get(R.string.schedule_off)
    val name = profiles.first { it.id == on.profileId }.name
    return if (on.startMinute == on.endMinute) texts.get(R.string.schedule_summary_all_day, name)
    else texts.get(R.string.schedule_summary, name, time(on.startMinute), time(on.endMinute))
}

/** What the schedule does to the active Profile at [now], or null if it does nothing. */
internal fun Config.scheduleNote(now: ZonedDateTime, texts: Texts, time: (Int) -> String): String? {
    val on = schedule?.takeIf { it.enabled } ?: return null
    val scheduled = profiles.first { it.id == on.profileId }.name
    val active = activeProfile.name
    val change = on.nextChange(now)?.let { time(it.minuteOfDay) }
    return when {
        on.profileId == activeProfileId ->
            if (change == null || !on.includes(now.minuteOfDay)) null
            else texts.get(R.string.schedule_note_already_active, active, change)
        change == null -> texts.get(R.string.schedule_note_all_day, scheduled, active)
        on.includes(now.minuteOfDay) -> texts.get(R.string.schedule_note_in_use, scheduled, change, active)
        else -> texts.get(R.string.schedule_note_later, scheduled, change)
    }
}
