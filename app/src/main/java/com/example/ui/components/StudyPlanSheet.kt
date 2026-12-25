package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.SessionScheduler
import com.example.data.local.BreakTriggerType
import com.example.data.local.PaceMode
import com.example.ui.theme.FolioTheme
import java.util.Calendar

data class StudyPlanConfig(
    val title: String,
    val paceMode: PaceMode,
    val pagesPerDay: Int,
    val targetFinishEpochDay: Long,
    val breakEnabled: Boolean,
    val breakTriggerType: BreakTriggerType,
    val breakEveryPages: Int,
    val breakEveryMinutes: Int,
    val breakDurationMinutes: Int,
    val skipWeekends: Boolean,
    val customRestDays: Set<Int> = emptySet()
)

private val weekdayChips = listOf(
    Calendar.SUNDAY to "Sun",
    Calendar.MONDAY to "Mon",
    Calendar.TUESDAY to "Tue",
    Calendar.WEDNESDAY to "Wed",
    Calendar.THURSDAY to "Thu",
    Calendar.FRIDAY to "Fri",
    Calendar.SATURDAY to "Sat"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyPlanSheet(
    initialTitle: String,
    totalPages: Int,
    startPage: Int = 1,
    initialConfig: StudyPlanConfig? = null,
    heading: String = "Plan daily sessions",
    confirmLabel: String = "Save study plan",
    onDismiss: () -> Unit,
    onConfirm: (StudyPlanConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { DateUtils.todayEpochDay() }
    val remainingPages = (totalPages - startPage + 1).coerceAtLeast(1)
    val defaultTarget = remember(remainingPages) {
        (today + ((remainingPages / 10).coerceAtLeast(2))).coerceAtLeast(today + 1)
    }

    var title by remember { mutableStateOf(initialConfig?.title ?: initialTitle) }
    var paceMode by remember { mutableStateOf(initialConfig?.paceMode ?: PaceMode.PAGES_PER_DAY) }
    var pagesPerDay by remember {
        mutableIntStateOf((initialConfig?.pagesPerDay ?: (remainingPages / 5).coerceIn(4, 15)).coerceIn(1, totalPages.coerceAtLeast(1)))
    }
    var targetEpochDay by remember {
        mutableLongStateOf((initialConfig?.targetFinishEpochDay ?: defaultTarget).coerceAtLeast(today))
    }
    var breakEnabled by remember { mutableStateOf(initialConfig?.breakEnabled ?: true) }
    var breakTrigger by remember { mutableStateOf(initialConfig?.breakTriggerType ?: BreakTriggerType.PAGES) }
    var breakEveryPages by remember { mutableIntStateOf(initialConfig?.breakEveryPages ?: 5) }
    var breakEveryMinutes by remember { mutableIntStateOf(initialConfig?.breakEveryMinutes ?: 20) }
    var breakDurationMinutes by remember { mutableIntStateOf(initialConfig?.breakDurationMinutes ?: 5) }
    var restDays by remember {
        mutableStateOf(
            when {
                initialConfig != null && initialConfig.customRestDays.isNotEmpty() -> initialConfig.customRestDays
                initialConfig?.skipWeekends == true -> setOf(Calendar.SATURDAY, Calendar.SUNDAY)
                else -> emptySet()
            }
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val preview = remember(totalPages, startPage, paceMode, pagesPerDay, targetEpochDay, restDays) {
        SessionScheduler.buildSchedule(
            bookId = 0L,
            totalPages = totalPages,
            startPage = startPage,
            paceMode = paceMode,
            pagesPerDay = pagesPerDay,
            targetFinishEpochDay = if (paceMode == PaceMode.TARGET_DATE) targetEpochDay else null,
            skipWeekends = restDays.contains(Calendar.SATURDAY) && restDays.contains(Calendar.SUNDAY),
            customRestDays = restDays,
            startEpochDay = today
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            FolioEyebrow(text = "$totalPages pages total")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = heading,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Book title") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_title_input")
            )

            Spacer(modifier = Modifier.height(20.dp))
            FolioEyebrow(text = "Divide sessions by")
            Spacer(modifier = Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = paceMode == PaceMode.PAGES_PER_DAY,
                    onClick = { paceMode = PaceMode.PAGES_PER_DAY },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("pace_pages_per_day_btn")
                ) {
                    Text("Pages / day", style = MaterialTheme.typography.labelLarge)
                }
                SegmentedButton(
                    selected = paceMode == PaceMode.TARGET_DATE,
                    onClick = { paceMode = PaceMode.TARGET_DATE },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("pace_target_date_btn")
                ) {
                    Text("Target date", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (paceMode == PaceMode.PAGES_PER_DAY) {
                StepperRow(
                    label = "Pages per session",
                    valueText = "$pagesPerDay pages",
                    onDecrement = { pagesPerDay = (pagesPerDay - 1).coerceAtLeast(1) },
                    onIncrement = { pagesPerDay = (pagesPerDay + 1).coerceAtMost(totalPages.coerceAtLeast(1)) },
                    decrementTag = "ppd_decrement",
                    incrementTag = "ppd_increment"
                )
            } else {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pick_target_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Finish by ${DateUtils.formatShortDate(targetEpochDay)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Custom Rest Days picker
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FolioEyebrow(text = "Custom rest days")
                if (restDays.isNotEmpty()) {
                    TextButton(onClick = { restDays = emptySet() }) {
                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text(
                text = "Tap any weekdays you want to keep reading-free.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weekdayChips.forEach { (dow, shortLabel) ->
                    val selected = restDays.contains(dow)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) FolioTheme.extendedColors.sageSoft
                                else FolioTheme.extendedColors.cardBackground
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) FolioTheme.extendedColors.sage else FolioTheme.extendedColors.hairline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                val next = if (selected) restDays - dow else restDays + dow
                                if (next.size < 7) restDays = next
                            }
                            .testTag("rest_day_$dow"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = FolioTheme.extendedColors.hairline)
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Study break timer",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Optional pause countdown inside each session",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = breakEnabled,
                    onCheckedChange = { breakEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("breaks_enabled_switch")
                )
            }

            if (breakEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = breakTrigger == BreakTriggerType.PAGES,
                        onClick = { breakTrigger = BreakTriggerType.PAGES },
                        label = { Text("Break by pages") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    FilterChip(
                        selected = breakTrigger == BreakTriggerType.MINUTES,
                        onClick = { breakTrigger = BreakTriggerType.MINUTES },
                        label = { Text("Break by minutes") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (breakTrigger == BreakTriggerType.PAGES) {
                    StepperRow(
                        label = "Pause every",
                        valueText = "$breakEveryPages pages",
                        onDecrement = { breakEveryPages = (breakEveryPages - 1).coerceAtLeast(1) },
                        onIncrement = { breakEveryPages = (breakEveryPages + 1).coerceAtMost(50) }
                    )
                } else {
                    StepperRow(
                        label = "Pause every",
                        valueText = "$breakEveryMinutes min",
                        onDecrement = { breakEveryMinutes = (breakEveryMinutes - 1).coerceAtLeast(1) },
                        onIncrement = { breakEveryMinutes = (breakEveryMinutes + 1).coerceAtMost(120) }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                // Custom break duration stepper (1–45 min) + quick presets
                StepperRow(
                    label = "Custom break length",
                    valueText = "$breakDurationMinutes min",
                    onDecrement = { breakDurationMinutes = (breakDurationMinutes - 1).coerceAtLeast(1) },
                    onIncrement = { breakDurationMinutes = (breakDurationMinutes + 1).coerceAtMost(45) },
                    decrementTag = "break_dur_dec",
                    incrementTag = "break_dur_inc"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 5, 10, 15).forEach { mins ->
                        FilterChip(
                            selected = breakDurationMinutes == mins,
                            onClick = { breakDurationMinutes = mins },
                            label = { Text("${mins}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FolioTheme.extendedColors.sageSoft,
                                selectedLabelColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            FolioCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = 14.dp
            ) {
                FolioEyebrow(text = "Schedule preview", color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${preview.studySessionCount} daily sessions · ~${preview.effectivePagesPerDay} pages/day",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                val breakSummary = if (breakEnabled) {
                    val trigger = if (breakTrigger == BreakTriggerType.PAGES) {
                        "every $breakEveryPages pages"
                    } else {
                        "every $breakEveryMinutes min"
                    }
                    "${breakDurationMinutes}m break $trigger · "
                } else {
                    "No breaks · "
                }
                val restSummary = if (preview.restDayCount > 0) "${preview.restDayCount} rest days · " else ""
                Text(
                    text = "$breakSummary${restSummary}finishes ${DateUtils.formatShortDate(preview.estimatedFinishEpochDay)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    onConfirm(
                        StudyPlanConfig(
                            title = title.trim().ifBlank { initialTitle },
                            paceMode = paceMode,
                            pagesPerDay = pagesPerDay,
                            targetFinishEpochDay = targetEpochDay,
                            breakEnabled = breakEnabled,
                            breakTriggerType = breakTrigger,
                            breakEveryPages = breakEveryPages,
                            breakEveryMinutes = breakEveryMinutes,
                            breakDurationMinutes = breakDurationMinutes,
                            skipWeekends = restDays.contains(Calendar.SATURDAY) && restDays.contains(Calendar.SUNDAY),
                            customRestDays = restDays
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_study_plan_button")
            ) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(targetEpochDay) { targetEpochDay * 86_400_000L }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            targetEpochDay = Math.floorDiv(millis, 86_400_000L).coerceAtLeast(today)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun StepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    decrementTag: String = "stepper_dec",
    incrementTag: String = "stepper_inc"
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = FolioTheme.extendedColors.cardBackground,
        border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.testTag(decrementTag)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = "Decrease $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.testTag(incrementTag)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Increase $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
