package com.example.localization

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.AppLanguage

@Immutable
interface AppStrings {
    val language: AppLanguage
    val appName: String

    // Navigation
    val navHome: String
    val navCalendar: String
    val navMonth: String
    val navDay: String
    val navHabits: String
    val navSettings: String

    // Common
    val today: String
    val save: String
    val cancel: String
    val delete: String
    val edit: String
    val add: String
    val undo: String
    val confirm: String
    val done: String
    val close: String
    val archive: String
    val unarchive: String
    val active: String
    val archived: String
    val moveUp: String
    val moveDown: String
    val optional: String
    val none: String

    // Month Screen
    val weekShort: String
    val monthPickerTitle: String
    val goodDay: String
    val mixedDay: String
    val badDay: String
    val noHabitsDay: String
    val monthGoals: String
    val weekGoals: String
    val quarterGoals: String
    val yearGoals: String
    val customGoals: String
    val quarterShort: String
    val goalsHubTitle: String
    val addDetailedGoal: String
    val goalScopeLabel: String
    val goalCategoryLabel: String
    val goalCategoryPlaceholder: String
    val goalCategoryPresets: List<String>
    val goalDeadlineLabel: String
    val goalDeadlinePreset14d: String
    val goalDeadlinePreset1m: String
    val goalDeadlinePreset3m: String
    val goalDeadlinePreset6m: String
    val goalDeadlinePreset1y: String
    val goalDaysLeftPrefix: String
    val goalOverdueLabel: String
    val goalDueTodayLabel: String
    val todayHabitsSectionTitle: String
    val goalsEmptyHint: String
    val addGoalPlaceholder: String
    val carryOverBannerTitle: String
    val carryOverAction: String
    val carryOverConfirmTitle: String
    val carryOverConfirmBody: String
    val linkToParentGoal: String
    val unlinkGoal: String
    val selectParentGoal: String
    val goalDeletedUndo: String

    // Week Screen
    val weekTitlePrefix: String
    val openWeekDetails: String
    val back: String
    val habitsDoneOf: String

    // Day Screen
    val dayNoteTitle: String
    val dayNotePlaceholder: String
    val dayHubTitle: String
    val dayHubSubtitle: String
    val dayPhotosTitle: String
    val dayAlarmsSectionTitle: String
    val dayAlarmsEmptyHint: String
    val openClockAlarmsButton: String
    val addHabitToDay: String
    val noHabitsForDayTitle: String
    val noHabitsForDaySubtitle: String
    val habitCheckedUndo: String
    val habitUncheckedUndo: String
    val customNumberLabel: String
    val clearValue: String
    val targetLabel: String
    val editPresets: String

    // Habits Manager & Editor
    val habitsManagerTitle: String
    val addHabit: String
    val editHabit: String
    val habitNameLabel: String
    val habitTypeLabel: String
    val habitTypeCheck: String
    val habitTypeNumber: String
    val habitSlotLabel: String
    val habitScopeLabel: String
    val scopeDayOnly: String
    val scopeFromDate: String
    val scopeAllMonth: String
    val habitIconLabel: String
    val habitColorLabel: String
    val targetValueLabel: String
    val presetsLabel: String
    val presetsHint: String
    val deleteHabitConfirmTitle: String
    val deleteHabitConfirmBody: String
    val noHabitsYetTitle: String
    val noHabitsYetSubtitle: String

    // Alarm & Reminder
    val enableAlarm: String
    val alarmTimeLabel: String
    val repeatDaysLabel: String
    val snoozeLabel: String
    val minutesShort: String
    val soundOptionLabel: String
    val soundSystem: String
    val pickSystemRingtone: String
    val defaultSystemRingtone: String
    val soundFile: String
    val soundRecording: String
    val pickAudioFile: String
    val selectedAudioFile: String
    val recordCustomSound: String
    val stopRecording: String
    val playPreview: String
    val stopPreview: String
    val recordedSoundReady: String
    val alarmBackgroundLabel: String
    val pickBackgroundImage: String
    val useDefaultBackground: String
    val customImageSelected: String
    val alarmActionDone: String
    val alarmActionSnooze: String
    val alarmActionDismiss: String
    val alarmHabitActionHint: String
    val alarmTitleFallback: String
    val alarmRingingSubtitle: String
    val testAlarmButton: String
    val testAlarmScheduled: String
    val testAlarmHabitName: String
    val micPermissionNeeded: String

    // Default slots
    val slotDefaultStart: String
    val slotDefaultMidday: String
    val slotDefaultEnd: String

    // Settings
    val settingsTitle: String
    val sleepSection: String
    val sleepTimeLabel: String
    val wakeTimeLabel: String
    val differentPerWeekday: String
    val slotsSection: String
    val addSlot: String
    val editSlot: String
    val slotNameLabel: String
    val slotTimeLabel: String
    val deleteSlotConfirmTitle: String
    val deleteSlotConfirmBody: String
    val cantDeleteLastSlot: String

    // Permissions
    val permissionsSection: String
    val permNotificationsTitle: String
    val permNotificationsDesc: String
    val permExactAlarmTitle: String
    val permExactAlarmDesc: String
    val permFullScreenTitle: String
    val permFullScreenDesc: String
    val permMicTitle: String
    val permMicDesc: String
    val permBatteryTitle: String
    val permBatteryDesc: String
    val statusGranted: String
    val statusActionNeeded: String
    val grantButton: String
    val openSettingsButton: String

    // Cloud Account & Free-Plan Sync
    val cloudAccountSection: String
    val cloudStatusConnected: String
    val cloudStatusLocalOnly: String
    val cloudSignInDesc: String
    val cloudSignInGoogleButton: String
    val cloudSigningIn: String
    val cloudSignOutButton: String
    val cloudSignOutConfirmTitle: String
    val cloudSignOutConfirmBody: String
    val cloudSignInErrorPrefix: String
    val cloudFreePlanNote: String

    // Google Calendar Recurrence, Duration & Hourly Views
    val calViewAgenda: String
    val calViewDay: String
    val calViewThreeDay: String
    val calViewWeek: String
    val calViewMonth: String
    val calAllDayLabel: String
    val calSleepHiddenLabel: String
    val calNoEventsUpcoming: String
    val calMenuTitle: String
    val calAddAtHourHint: String
    val calRescheduledToast: String
    val calDropSleepBlocked: String
    val habitAllDayLabel: String
    val habitStartTimeLabel: String
    val habitEndTimeLabel: String
    val habitDurationLabel: String
    val habitSleepConflictWarning: String
    val habitEndAfterStartWarning: String
    val habitAppearanceLabel: String
    val habitTimeDurationLabel: String
    val habitAlarmMediaLabel: String
    val habitAutoSlotPrefix: String
    val habitAlarmOffLabel: String
    val habitAlarmOnLabel: String
    val repeatSectionLabel: String
    val repeatOnce: String
    val repeatDaily: String
    val repeatWeekly: String
    val repeatMonthly: String
    val repeatYearly: String
    val repeatCustom: String
    val repeatCustomTitle: String
    val repeatEveryLabel: String
    val repeatUnitDays: String
    val repeatUnitWeeks: String
    val repeatUnitMonths: String
    val repeatUnitYears: String
    val repeatOnWeekdays: String
    val repeatEndsLabel: String
    val repeatEndsNever: String
    val repeatEndsOnDate: String
    val repeatEndsAfter: String
    val repeatPickEndDate: String
    val repeatOccurrencesUnit: String
    val repeatDone: String
    val repeatUntilPrefix: String
    val recurringDeleteTitle: String
    val recurringEditTitle: String
    val recurringScopeThisOnly: String
    val recurringScopeThisOnlyHint: String
    val recurringScopeThisAndFollowing: String
    val recurringScopeAll: String
    val habitDeletedThisDayUndo: String
    val habitDeletedSeriesUndo: String
    val habitQuickActionsTitle: String
    val habitDeleteThisDayAction: String
    val habitDeleteFollowingAction: String
    val habitDeleteAllAction: String
    fun repeatEveryNDays(n: Int): String
    fun repeatEveryNWeeks(n: Int): String
    fun repeatEveryNMonths(n: Int): String
    fun repeatEveryNYears(n: Int): String
    fun repeatMonthlyDayLabel(day: Int): String
    fun repeatMonthlyOrdinalLabel(ordinal: Int, weekdayName: String): String
    fun repeatCountSuffix(count: Int): String

    // Part 2: Voice notes
    val voiceHoldReleaseHint: String
    val voiceRecordingReleaseNow: String
    val voiceSlideToCancel: String
    val voiceStopAndSave: String
    val voiceCancelRecording: String
    val voiceRecordingsTitle: String
    val voiceRenameTitle: String
    val voiceDeleteConfirmTitle: String
    val voiceDeleteConfirmBody: String
    val voiceDefaultTitlePrefix: String
    val voiceNotificationTitle: String
    val voiceNotificationBody: String
    val voiceSavedMessage: String
    val voiceCancelledMessage: String
    val voiceSlideToLock: String
    val voiceLockedStatus: String
    val voiceSlideForCamera: String
    val quickCameraTitle: String
    val quickCameraHint: String
    val quickCameraRetake: String
    val quickCameraSave: String
    val quickCameraSaved: String
    val quickCameraPermissionNeeded: String
    val quickCameraCaptureError: String
    val quickCameraShort: String
    val voiceLockShort: String
    val quickCameraSwitchLens: String

    // Part 2: Day Timeline
    val timelineHoursShort: String
    val timelineMinutesShort: String
    val timelineDoneForToday: String
    val timelineOverrunContentDescFormat: String

    // Part 2: Widgets
    val widgetNoHabitsToday: String
    val widgetNoGoals: String
    val habitMissedLabel: String
    val widgetDayFinishedMsg: String
    val widgetDayWrapUpMsg: String
    val widgetOpenApp: String

    // Part 3: Streaks, Freezes & Mascot
    val streakDaysUnit: String
    val streakFreezesLeft: String
    val streakManualFreezeBtn: String
    val streakManualFreezeApplied: String
    val streakNoFreezesLeft: String
    val streakMilestoneTitle: String
    val mascotMsgPerfectDay: String
    val mascotMsgProud: String
    val mascotMsgHappy: String
    val mascotMsgSleepy: String
    val mascotMsgWorried: String
    val mascotMsgFrozen: String
    val mascotMsgMelting: String

    // Part 3: Stats & Analysis
    val statsTitle: String
    val statsOpenButton: String
    val statsOverallRate: String
    val statsDailyChartTitle: String
    val statsDailyChartSubtitle: String
    val statsGoalRingsTitle: String
    val statsBestDays: String
    val statsWorstDays: String
    val statsTapBadDayHint: String
    val statsBestHabits: String
    val statsWeakHabits: String
    val statsLongestStreaks: String
    val statsWeakPeriods: String
    val statsWeekdaysTitle: String
    val statsConclusionsTitle: String
    val statsNoDataYet: String
    val statsBadDayDetailTitle: String
    val statsNoNoteForDay: String
    val statsNoVoiceForDay: String
    val statsOpenFullDay: String

    // Part 3: Export, AI Copy & Backup/Restore
    val exportSectionTitle: String
    val exportScopeAll: String
    val exportScopeMonth: String
    val exportScopeLast30: String
    val exportZipButton: String
    val copyForAiButton: String
    val copyForAiSuccess: String
    val exportErrorMsg: String
    val backupSectionTitle: String
    val backupCreateButton: String
    val backupRestoreButton: String
    val backupRestoreConfirmTitle: String
    val backupRestoreConfirmBody: String
    val backupSuccessMsg: String
    val restoreSuccessMsg: String
    val backupErrorMsg: String

    // Part 3: Polish (Nightly Summary, Copy Last Month, Onboarding)
    val nightlySummarySection: String
    val nightlySummaryToggle: String
    val nightlySummaryTime: String
    val nightlyNotifTitle: String
    val nightlyNotifBodyPrefix: String
    val nightlyNotifEmptyBody: String
    val copyLastMonthButton: String
    val copyLastMonthTitle: String
    val copyLastMonthBody: String
    val copyLastMonthSuccess: String
    val copyLastMonthNothing: String
    val guideWelcomeTitle: String
    val guideWelcomeSubtitle: String
    val guideStep1Title: String
    val guideStep1Body: String
    val guideStep2Title: String
    val guideStep2Body: String
    val guideStep3Title: String
    val guideStep3Body: String
    val guideStep4Title: String
    val guideStep4Body: String
    val guideStartButton: String

    // Display Size, Font Scaling & Accessibility

    // Element Visibility Customization

    // Complete Clock Hub (Alarms, Timer, Stopwatch, World Clock)
    val clockHubTitle: String
    val clockTabAlarms: String
    val clockTabTimer: String
    val clockAddAlarm: String
    val clockEditAlarm: String
    val clockAlarmLabelHint: String
    val clockAlarmOneTime: String
    val clockAlarmEveryDay: String
    val clockAlarmVibrate: String
    val clockAlarmGradualVolume: String
    val clockAlarmSnoozeCount: String
    val clockAlarmSnoozeUnlimited: String
    val clockAlarmSkipNext: String
    val clockAlarmSkippedNext: String
    val clockAlarmLinkHabit: String
    val clockAlarmNoLinkedHabit: String
    val clockAlarmStandaloneBadge: String
    val clockAlarmHabitBadge: String
    val clockStandaloneAlarmsSection: String
    val clockHabitAlarmsSection: String
    val clockNoAlarmsTitle: String
    val clockNoAlarmsSubtitle: String
    val clockTimerHours: String
    val clockTimerMinutes: String
    val clockTimerSeconds: String
    val clockTimerLabelHint: String
    val clockTimerStart: String
    val clockTimerPause: String
    val clockTimerResume: String
    val clockTimerReset: String
    val clockTimerPlusOneMin: String
    val clockTimerEndsAt: String
    val clockTimerFinishedTitle: String
    val clockTimerPresetsTitle: String
    val clockTimerActiveTitle: String

    // Sharing, Multi-Select & Playback Speed
    val share: String
    val selectMode: String
    val selectAll: String
    val clearSelection: String
    val shareSelected: String
    val shareNoValidFiles: String
    val shareSkippedMissingFormat: String
    val selectedCountFormat: String
    val playbackSpeedLabel: String
    val timerDefaultName: String
    val alarmImgRotate: String
    val alarmImgFlip: String
    val alarmImgCrop: String
    val alarmImgReplace: String
    val alarmImgRemove: String
    val fontStyleSectionTitle: String
    val fontStyleArtisticLabel: String
    val fontStyleArtisticDesc: String
    val fontStyleClassicLabel: String
    val fontStyleClassicDesc: String

    // Cloud Sync & Chunked Media Sync
    val cloudSyncNowButton: String
    val cloudSyncingStatus: String
    val cloudSyncIdleStatus: String
    val cloudSyncErrorPrefix: String
    val cloudLastSyncedFormat: String
    val cloudNeverSynced: String
    val cloudWifiOnlyMediaToggle: String
    val cloudWifiOnlyMediaDesc: String
    val cloudMediaSyncToggle: String
    val cloudMediaSyncDesc: String
    val cloudMediaStatusSynced: String
    val cloudMediaStatusCloudOnly: String
    val cloudMediaStatusUploadingFormat: String
    val cloudMediaStatusDownloadingFormat: String
    val cloudMediaStatusError: String
    val cloudMediaStatusTooLarge: String
    val cloudMediaTapToDownload: String
    val cloudMediaRetry: String
    val cloudRemoteAlarmToggle: String
    val cloudRemoteAlarmDesc: String

    // Remote Cross-Device Alarm Control
    val remoteAlarmBannerTitleFormat: String
    val remoteTimerBannerTitleFormat: String
    val remoteAlarmStopBtn: String
    val remoteAlarmSnoozeBtn: String
    val remoteAlarmDoneBtn: String
    val remoteAlarmSendingAction: String
    val remoteAlarmStoppedFromOther: String
    val remoteAlarmSnoozedFromOther: String
    val remoteAlarmDoneFromOther: String
    val cloudFullResyncButton: String

    // Month & Weekday names
    val monthNames: List<String>
    val weekdayShortIso: List<String> // Index 0 = Monday .. 6 = Sunday
    val weekdayFullIso: List<String>  // Index 0 = Monday .. 6 = Sunday

    fun monthName(month1To12: Int): String =
        monthNames.getOrElse((month1To12 - 1).coerceIn(0, 11)) { "" }

    fun weekdayShort(isoDay1To7: Int): String =
        weekdayShortIso.getOrElse((isoDay1To7 - 1).coerceIn(0, 6)) { "" }

    fun weekdayFull(isoDay1To7: Int): String =
        weekdayFullIso.getOrElse((isoDay1To7 - 1).coerceIn(0, 6)) { "" }
}

object ArabicStrings : AppStrings {
    override val language = AppLanguage.AR
    override val appName = "عاداتي"
    override val navHome = "الرئيسية"
    override val navCalendar = "التقويم"
    override val navMonth = "الشهر"
    override val navDay = "اليوم"
    override val navHabits = "العادات"
    override val navSettings = "الإعدادات"
    override val today = "اليوم"
    override val save = "حفظ"
    override val cancel = "إلغاء"
    override val delete = "حذف"
    override val edit = "تعديل"
    override val add = "إضافة"
    override val undo = "تراجع"
    override val confirm = "تأكيد"
    override val done = "تم"
    override val close = "إغلاق"
    override val archive = "أرشفة"
    override val unarchive = "استعادة"
    override val active = "النشطة"
    override val archived = "المؤرشفة"
    override val moveUp = "تحريك لأعلى"
    override val moveDown = "تحريك لأسفل"
    override val optional = "اختياري"
    override val none = "بدون"
    override val weekShort = "أ"
    override val monthPickerTitle = "اختيار الشهر والأيام"
    override val goodDay = "يوم ممتاز"
    override val mixedDay = "يوم متوسط"
    override val badDay = "يوم ضعيف"
    override val noHabitsDay = "لا توجد عادات"
    override val monthGoals = "أهداف الشهر"
    override val weekGoals = "أهداف الأسبوع"
    override val quarterGoals = "3 شهور"
    override val yearGoals = "السنة"
    override val customGoals = "مخصص"
    override val quarterShort = "ر"
    override val goalsHubTitle = "مركز الأهداف"
    override val addDetailedGoal = "هدف مفصّل"
    override val goalScopeLabel = "مدة الهدف"
    override val goalCategoryLabel = "المجال أو المشروع (اختياري)"
    override val goalCategoryPlaceholder = "مثال: صحة، عمل، تعلم، مالي..."
    override val goalCategoryPresets = listOf("صحة", "عمل", "تعلم", "مالي", "شخصي")
    override val goalDeadlineLabel = "تاريخ الاستهداف (اختياري)"
    override val goalDeadlinePreset14d = "+14 يوم"
    override val goalDeadlinePreset1m = "+شهر"
    override val goalDeadlinePreset3m = "+3 شهور"
    override val goalDeadlinePreset6m = "+6 شهور"
    override val goalDeadlinePreset1y = "+سنة"
    override val goalDaysLeftPrefix = "باقي"
    override val goalOverdueLabel = "فات موعده"
    override val goalDueTodayLabel = "اليوم"
    override val todayHabitsSectionTitle = "عادات اليوم"
    override val goalsEmptyHint = "لا توجد أهداف بعد — اكتب هدفاً واضغط إدخال"
    override val addGoalPlaceholder = "أضف هدفاً سريعاً..."
    override val carryOverBannerTitle = "يوجد أهداف غير مكتملة من الفترة السابقة"
    override val carryOverAction = "ترحيل"
    override val carryOverConfirmTitle = "ترحيل الأهداف غير المكتملة؟"
    override val carryOverConfirmBody = "سيتم نسخ الأهداف التي لم تكتمل إلى هذه الفترة."
    override val linkToParentGoal = "ربط بهدف أكبر"
    override val unlinkGoal = "إلغاء الربط"
    override val selectParentGoal = "اختر الهدف المرتبط"
    override val goalDeletedUndo = "تم حذف الهدف"
    override val weekTitlePrefix = "أسبوع"
    override val openWeekDetails = "تفاصيل الأسبوع"
    override val back = "رجوع"
    override val habitsDoneOf = "من"
    override val dayNoteTitle = "ملاحظة اليوم"
    override val dayNotePlaceholder = "اكتب ملاحظاتك أو ملخص يومك هنا..."
    override val dayHubTitle = "الصور والتسجيلات والمنبهات"
    override val dayHubSubtitle = "صور اليوم والتسجيلات الصوتية والتذكيرات"
    override val dayPhotosTitle = "صور اليوم"
    override val dayAlarmsSectionTitle = "المنبهات والتذكيرات"
    override val dayAlarmsEmptyHint = "لا توجد تذكيرات مفعّلة لهذا اليوم."
    override val openClockAlarmsButton = "إدارة جميع المنبهات"
    override val addHabitToDay = "إضافة عادة لهذا اليوم"
    override val noHabitsForDayTitle = "يومك فاضي لسه!"
    override val noHabitsForDaySubtitle = "ابدأ بإضافة أول عادة لك في أي فترة من اليوم."
    override val habitCheckedUndo = "تم إنجاز العادة"
    override val habitUncheckedUndo = "تم إلغاء الإنجاز"
    override val customNumberLabel = "رقم مخصص"
    override val clearValue = "مسح القيمة"
    override val targetLabel = "الهدف"
    override val editPresets = "تعديل الأرقام الجاهزة"
    override val habitsManagerTitle = "إدارة العادات"
    override val addHabit = "عادة جديدة"
    override val editHabit = "تعديل العادة"
    override val habitNameLabel = "اسم العادة"
    override val habitTypeLabel = "نوع العادة"
    override val habitTypeCheck = "علامة صح"
    override val habitTypeNumber = "برقم (مثل تمرين الضغط)"
    override val habitSlotLabel = "فترة اليوم"
    override val habitScopeLabel = "تظهر في"
    override val scopeDayOnly = "هذا اليوم فقط"
    override val scopeFromDate = "من اليوم فصاعداً"
    override val scopeAllMonth = "كل أيام الشهر"
    override val habitIconLabel = "الأيقونة"
    override val habitColorLabel = "اللون"
    override val targetValueLabel = "الهدف اليومي (اختياري)"
    override val presetsLabel = "الأرقام السريعة (مفصولة بفاصلة)"
    override val presetsHint = "مثال: 5, 10, 15, 20, 30"
    override val deleteHabitConfirmTitle = "حذف العادة؟"
    override val deleteHabitConfirmBody = "سيتم حذف العادة وسجلها والمنبه الخاص بها نهائياً."
    override val noHabitsYetTitle = "لا توجد عادات بعد"
    override val noHabitsYetSubtitle = "اضغط + لإنشاء عادات شهرك بالطريقة التي تناسبك."
    override val enableAlarm = "تفعيل منبه للعادة"
    override val alarmTimeLabel = "وقت المنبه"
    override val repeatDaysLabel = "أيام التكرار"
    override val snoozeLabel = "مدة الغفوة"
    override val minutesShort = "د"
    override val soundOptionLabel = "صوت المنبه"
    override val soundSystem = "نغمة النظام"
    override val pickSystemRingtone = "اختيار نغمة من النظام"
    override val defaultSystemRingtone = "النغمة الافتراضية"
    override val soundFile = "ملف من الموبايل"
    override val soundRecording = "تسجيل صوتي"
    override val pickAudioFile = "اختيار ملف صوتي"
    override val selectedAudioFile = "تم اختيار ملف صوتي"
    override val recordCustomSound = "تسجيل صوت الآن"
    override val stopRecording = "إيقاف التسجيل"
    override val playPreview = "سماع الصوت"
    override val stopPreview = "إيقاف"
    override val recordedSoundReady = "التسجيل الصوتي جاهز"
    override val alarmBackgroundLabel = "صورة خلفية المنبه"
    override val pickBackgroundImage = "اختيار صورة من المعرض"
    override val useDefaultBackground = "الخلفية الافتراضية"
    override val customImageSelected = "تم اختيار صورة مخصصة"
    override val alarmActionDone = "تم الإنجاز"
    override val alarmActionSnooze = "غفوة"
    override val alarmActionDismiss = "إغلاق"
    override val alarmHabitActionHint = "إغلاق يسجّلها غير منفذة • تم الإنجاز يسجّلها منجزة"
    override val alarmTitleFallback = "حان وقت عادتك!"
    override val alarmRingingSubtitle = "منبه عاداتي"
    override val testAlarmButton = "تجربة المنبه (بعد 5 ثواني)"
    override val testAlarmScheduled = "سيرن منبه التجربة بعد 5 ثواني — يمكنك قفل الشاشة الآن!"
    override val testAlarmHabitName = "تجربة منبه عاداتي"
    override val micPermissionNeeded = "محتاجين إذن الميكروفون عشان تسجّل صوت للمنبه."
    override val slotDefaultStart = "بداية اليوم"
    override val slotDefaultMidday = "منتصف اليوم"
    override val slotDefaultEnd = "نهاية اليوم"
    override val settingsTitle = "الإعدادات"
    override val sleepSection = "مواعيد النوم والصحيان"
    override val sleepTimeLabel = "وقت النوم"
    override val wakeTimeLabel = "وقت الصحيان"
    override val differentPerWeekday = "مواعيد مختلفة حسب اليوم"
    override val slotsSection = "فترات اليوم"
    override val addSlot = "إضافة فترة"
    override val editSlot = "تعديل الفترة"
    override val slotNameLabel = "اسم الفترة"
    override val slotTimeLabel = "الوقت"
    override val deleteSlotConfirmTitle = "حذف الفترة؟"
    override val deleteSlotConfirmBody = "سيتم نقل عادات هذه الفترة إلى الفترة الأولى تلقائياً."
    override val cantDeleteLastSlot = "يجب أن تبقى فترة واحدة على الأقل."
    override val permissionsSection = "أذونات المنبه والموثوقية"
    override val permNotificationsTitle = "الإشعارات"
    override val permNotificationsDesc = "لازمة لإظهار تنبيه المنبه على الشاشة."
    override val permExactAlarmTitle = "المنبهات الدقيقة"
    override val permExactAlarmDesc = "تضمن رنين المنبه في الدقيقة المضبوطة حتى والموبايل نايم."
    override val permFullScreenTitle = "الظهور فوق شاشة القفل"
    override val permFullScreenDesc = "تفتح شاشة المنبه بالصورة والأزرار والموبايل مقفول."
    override val permMicTitle = "الميكروفون (اختياري)"
    override val permMicDesc = "فقط لو أردت تسجيل نغمة بصوتك للمنبه."
    override val permBatteryTitle = "عدم تقييد البطارية"
    override val permBatteryDesc = "يمنع الموبايل من إغلاق المنبهات في الخلفية."
    override val statusGranted = "مفعّل"
    override val statusActionNeeded = "يحتاج تفعيل"
    override val grantButton = "تفعيل"
    override val openSettingsButton = "فتح الإعداد"
    override val cloudAccountSection = "حساب Google والمزامنة"
    override val cloudStatusConnected = "متصل"
    override val cloudStatusLocalOnly = "محلي فقط"
    override val cloudSignInDesc = "سجّل دخولك بحساب Google لمزامنة عاداتك وأهدافك ومنبهاتك بين أجهزتك. التطبيق يظل يعمل محليًا بدون تسجيل دخول."
    override val cloudSignInGoogleButton = "تسجيل الدخول بحساب Google"
    override val cloudSigningIn = "جاري تسجيل الدخول…"
    override val cloudSignOutButton = "تسجيل الخروج"
    override val cloudSignOutConfirmTitle = "تسجيل الخروج؟"
    override val cloudSignOutConfirmBody = "ستتوقف المزامنة السحابية على هذا الجهاز، وتبقى بياناتك المحلية محفوظة عليه."
    override val cloudSignInErrorPrefix = "تعذّر تسجيل الدخول"
    override val cloudFreePlanNote = "مزامنة البيانات والإعدادات والملفات الصوتية والصور (بتقنية التقطيع الآمن 512 KiB) وإيقاف المنبهات عن بُعد عبر Firestore."
    override val calViewAgenda = "جدول المواعيد"
    override val calViewDay = "يوم"
    override val calViewThreeDay = "3 أيام"
    override val calViewWeek = "أسبوع"
    override val calViewMonth = "شهر"
    override val calAllDayLabel = "طوال اليوم"
    override val calSleepHiddenLabel = "وقت النوم مخفي ومقفل"
    override val calNoEventsUpcoming = "لا توجد عادات مجدولة في الأيام القادمة."
    override val calMenuTitle = "طريقة عرض التقويم"
    override val calAddAtHourHint = "اضغط على أي ساعة متاحة لإضافة عادة"
    override val calRescheduledToast = "تم نقل المهمة إلى %s"
    override val calDropSleepBlocked = "لا يمكن الإفلات داخل وقت النوم"
    override val habitAllDayLabel = "طوال اليوم"
    override val habitStartTimeLabel = "وقت البداية"
    override val habitEndTimeLabel = "وقت النهاية"
    override val habitDurationLabel = "المدة"
    override val habitSleepConflictWarning = "هذا الوقت يقع داخل ساعات النوم المقفلة. غيّر وقت النوم من الإعدادات أولًا."
    override val habitEndAfterStartWarning = "يجب أن يكون وقت النهاية بعد وقت البداية."
    override val habitAppearanceLabel = "اللون والأيقونة"
    override val habitTimeDurationLabel = "الوقت والمدة"
    override val habitAlarmMediaLabel = "المنبه والصوت والصورة"
    override val habitAutoSlotPrefix = "فترة تلقائية"
    override val habitAlarmOffLabel = "مغلق"
    override val habitAlarmOnLabel = "مفعّل"
    override val repeatSectionLabel = "التكرار"
    override val repeatOnce = "مرة واحدة"
    override val repeatDaily = "يوميًا"
    override val repeatWeekly = "أسبوعيًا"
    override val repeatMonthly = "شهريًا"
    override val repeatYearly = "سنويًا"
    override val repeatCustom = "مخصص..."
    override val repeatCustomTitle = "تكرار مخصص"
    override val repeatEveryLabel = "يتكرر كل"
    override val repeatUnitDays = "يوم"
    override val repeatUnitWeeks = "أسبوع"
    override val repeatUnitMonths = "شهر"
    override val repeatUnitYears = "سنة"
    override val repeatOnWeekdays = "في أيام"
    override val repeatEndsLabel = "ينتهي"
    override val repeatEndsNever = "أبدًا"
    override val repeatEndsOnDate = "في تاريخ"
    override val repeatEndsAfter = "بعد عدد"
    override val repeatPickEndDate = "اختر التاريخ"
    override val repeatOccurrencesUnit = "مرة"
    override val repeatDone = "تم"
    override val repeatUntilPrefix = "حتى"
    override val recurringDeleteTitle = "حذف العادة المتكررة"
    override val recurringEditTitle = "تعديل العادة المتكررة"
    override val recurringScopeThisOnly = "هذا اليوم فقط"
    override val recurringScopeThisOnlyHint = "يستثني هذا اليوم فقط ويبقي باقي الأيام متكررة كالمعتاد، مع إيقاف منبه العادة ومنبه الساعة المرتبط بها لهذا اليوم فقط."
    override val recurringScopeThisAndFollowing = "هذا اليوم وكل ما بعده"
    override val recurringScopeAll = "كل التكرارات"
    override val habitDeletedThisDayUndo = "تم حذف العادة من هذا اليوم"
    override val habitDeletedSeriesUndo = "تم حذف العادة"
    override val habitQuickActionsTitle = "خيارات العادة"
    override val habitDeleteThisDayAction = "حذف من هذا اليوم فقط"
    override val habitDeleteFollowingAction = "حذف هذا اليوم والأيام القادمة"
    override val habitDeleteAllAction = "حذف العادة بالكامل"
    override fun repeatEveryNDays(n: Int) = "كل $n أيام"
    override fun repeatEveryNWeeks(n: Int) = "كل $n أسابيع"
    override fun repeatEveryNMonths(n: Int) = "كل $n أشهر"
    override fun repeatEveryNYears(n: Int) = "كل $n سنوات"
    override fun repeatMonthlyDayLabel(day: Int) = "يوم $day من الشهر"
    override fun repeatMonthlyOrdinalLabel(ordinal: Int, weekdayName: String): String {
        val ord = when (ordinal) {
            1 -> "أول"
            2 -> "ثاني"
            3 -> "ثالث"
            4 -> "رابع"
            else -> "آخر"
        }
        return "$ord $weekdayName"
    }
    override fun repeatCountSuffix(count: Int) = "$count مرات"
    override val voiceHoldReleaseHint = "اضغط باستمرار للتسجيل — ارفع إيدك للحفظ"
    override val voiceRecordingReleaseNow = "جاري التسجيل... ارفع إيدك للحفظ"
    override val voiceSlideToCancel = "اسحب للجنب للإلغاء"
    override val voiceStopAndSave = "حفظ التسجيل"
    override val voiceCancelRecording = "إلغاء"
    override val voiceRecordingsTitle = "تسجيلات اليوم الصوتية"
    override val voiceRenameTitle = "تغيير اسم التسجيل"
    override val voiceDeleteConfirmTitle = "حذف التسجيل الصوتي؟"
    override val voiceDeleteConfirmBody = "سيتم حذف ملف الصوت نهائياً من هذا اليوم."
    override val voiceDefaultTitlePrefix = "تسجيل صوتي"
    override val voiceNotificationTitle = "جاري تسجيل ملاحظة صوتية"
    override val voiceNotificationBody = "عاداتي يسجّل صوتك الآن — اضغط للإيقاف والحفظ"
    override val voiceSavedMessage = "تم حفظ التسجيل الصوتي في يوم النهاردة"
    override val voiceCancelledMessage = "تم إلغاء التسجيل"
    override val voiceSlideToLock = "اسحب للأعلى أو لليمين للقفل"
    override val voiceLockedStatus = "التسجيل مقفل — اضغط ✓ للحفظ"
    override val voiceSlideForCamera = "اسحب لليسار للكاميرا"
    override val quickCameraTitle = "التقاط سريع 1:1"
    override val quickCameraHint = "بدون زوم — اضغط للالتقاط الفوري"
    override val quickCameraRetake = "إعادة التصوير"
    override val quickCameraSave = "حفظ"
    override val quickCameraSaved = "تم حفظ الصورة في يوم النهاردة"
    override val quickCameraPermissionNeeded = "مطلوب إذن الكاميرا للالتقاط السريع"
    override val quickCameraCaptureError = "تعذر التقاط الصورة، حاول مرة أخرى"
    override val quickCameraShort = "كاميرا"
    override val voiceLockShort = "قفل"
    override val quickCameraSwitchLens = "تبديل الكاميرا"
    override val timelineHoursShort = "س"
    override val timelineMinutesShort = "د"
    override val timelineDoneForToday = "وقت النوم"
    override val timelineOverrunContentDescFormat = "تجاوزت وقت النوم بمقدار %s"
    override val widgetNoHabitsToday = "لا توجد عادات اليوم — اضغط +"
    override val widgetNoGoals = "لا توجد أهداف بعد"
    override val habitMissedLabel = "غير منفذة"
    override val widgetDayFinishedMsg = "انتهت عادات اليوم — أحسنت!"
    override val widgetDayWrapUpMsg = "انتهت قائمة اليوم"
    override val widgetOpenApp = "فتح التطبيق"
    override val streakDaysUnit = "يوم"
    override val streakFreezesLeft = "تجميدات متاحة هذا الشهر"
    override val streakManualFreezeBtn = "احمِ شعلتي بالتجميد"
    override val streakManualFreezeApplied = "تم تجميد السلسلة وحمايتها لليوم ❄️"
    override val streakNoFreezesLeft = "لا توجد تجميدات متاحة حالياً — أنجز 3 أيام 100% لكسب تجميد جديد!"
    override val streakMilestoneTitle = "إنجاز رائع!"
    override val mascotMsgPerfectDay = "يوم 100%! نارك مولّعة يا بطل 🔥"
    override val mascotMsgProud = "إنجاز قوي النهاردة — استمر كده!"
    override val mascotMsgHappy = "بداية جميلة، كمل خطوة بخطوة!"
    override val mascotMsgSleepy = "وقت النوم قرّب — راجع يومك وارتاح 🌙"
    override val mascotMsgWorried = "سلسلتك في خطر النهاردة — لحّق تحافظ عليها!"
    override val mascotMsgFrozen = "لا تقلق! التجميد حمى سلسلتك ❄️"
    override val mascotMsgMelting = "التلج داب ورجعت الشعلة تشتعل من تاني!"
    override val statsTitle = "التحليل والإحصائيات"
    override val statsOpenButton = "التحليل"
    override val statsOverallRate = "نسبة الالتزام في الشهر"
    override val statsDailyChartTitle = "منحنى إنجاز الشهر"
    override val statsDailyChartSubtitle = "تطور أدائك يوم بيوم (على مقياس من 2 إلى 18)"
    override val statsGoalRingsTitle = "حلقات إنجاز الأهداف"
    override val statsBestDays = "أفضل أيامك"
    override val statsWorstDays = "أضعف أيامك"
    override val statsTapBadDayHint = "اضغط على أي يوم ضعيف لتسمع تسجيلاته وتقرأ ملاحظته"
    override val statsBestHabits = "أقوى العادات"
    override val statsWeakHabits = "عادات محتاجة تركيز"
    override val statsLongestStreaks = "أطول سلاسل الاستمرار"
    override val statsWeakPeriods = "أداء فترات اليوم"
    override val statsWeekdaysTitle = "أداؤك حسب أيام الأسبوع"
    override val statsConclusionsTitle = "الخلاصة بكلام بسيط"
    override val statsNoDataYet = "سجّل بعض الأيام في هذا الشهر عشان يظهر التحليل والمنحنى."
    override val statsBadDayDetailTitle = "تفاصيل اليوم الضعيف"
    override val statsNoNoteForDay = "لا توجد ملاحظة مكتوبة في هذا اليوم."
    override val statsNoVoiceForDay = "لا توجد تسجيلات صوتية في هذا اليوم."
    override val statsOpenFullDay = "فتح اليوم بالكامل"
    override val exportSectionTitle = "التصدير والمشاركة"
    override val exportScopeAll = "كل البيانات"
    override val exportScopeMonth = "الشهر الحالي"
    override val exportScopeLast30 = "آخر 30 يوم"
    override val exportZipButton = "تصدير ملف مضغوط (ZIP)"
    override val copyForAiButton = "نسخ ملخص جاهز للذكاء الاصطناعي"
    override val copyForAiSuccess = "تم النسخ! افتح ChatGPT أو Claude والصقه مباشرة"
    override val exportErrorMsg = "تعذّر إنشاء ملف التصدير — حاول مرة أخرى."
    override val backupSectionTitle = "النسخ الاحتياطي والاستعادة"
    override val backupCreateButton = "حفظ نسخة احتياطية كاملة"
    override val backupRestoreButton = "استعادة من نسخة احتياطية"
    override val backupRestoreConfirmTitle = "استعادة النسخة الاحتياطية؟"
    override val backupRestoreConfirmBody = "سيتم استبدال كل البيانات الحالية بمحتوى ملف النسخة الاحتياطية (العادات، السجل، الأهداف، التسجيلات، والمنبهات)."
    override val backupSuccessMsg = "تم حفظ النسخة الاحتياطية الكاملة بنجاح ✅"
    override val restoreSuccessMsg = "تمت استعادة كل بياناتك بنجاح ✅"
    override val backupErrorMsg = "الملف غير صالح أو تعذّرت العملية."
    override val nightlySummarySection = "ملخص المساء"
    override val nightlySummaryToggle = "إشعار يومي بنتيجة اليوم"
    override val nightlySummaryTime = "وقت إشعار المساء"
    override val nightlyNotifTitle = "ملخص يومك في عاداتي"
    override val nightlyNotifBodyPrefix = "أنجزت اليوم"
    override val nightlyNotifEmptyBody = "يوم جديد مستنيك — افتح عاداتي وراجع خطتك!"
    override val copyLastMonthButton = "نسخ الشهر اللي فات"
    override val copyLastMonthTitle = "نسخ عادات وأهداف الشهر السابق؟"
    override val copyLastMonthBody = "سيتم نسخ عادات الشهر السابق وأهداف الشهر إلى هذا الشهر بدون تكرار."
    override val copyLastMonthSuccess = "تم نسخ عادات وأهداف الشهر السابق بنجاح ✅"
    override val copyLastMonthNothing = "لا توجد عادات أو أهداف جديدة لنسخها من الشهر السابق."
    override val guideWelcomeTitle = "أهلاً بك في عاداتي 🔥"
    override val guideWelcomeSubtitle = "مساعدك اليومي لبناء عاداتك بهدوء ووضوح — كله على موبايلك بدون نت."
    override val guideStep1Title = "1. تقويم الشهر وأهدافك"
    override val guideStep1Body = "تابع ألوان أيامك (ممتاز / متوسط / ضعيف)، واضغط على أي أسبوع أو يوم للتفاصيل."
    override val guideStep2Title = "2. المنبه الحقيقي والميكروفون"
    override val guideStep2Body = "اضبط منبه لكل عادة بصوتك وصورتك، واضغط مطوّلاً على زر الميكروفون في الشريط السفلي لتسجيل ملاحظة صوتية فورية."
    override val guideStep3Title = "3. الشعلات والتجميد والتحليل"
    override val guideStep3Body = "الاستمرار يولّع شعلتك، والتجميد يحميك لو تعثرت، وفي صفحة التحليل تقدر تصدّر كل شيء أو تنسخ ملخص جاهز لـ ChatGPT."
    override val guideStep4Title = "4. نصيحة مهمة للمنبهات"
    override val guideStep4Body = "عند تشغيل المنبه أو الميكروفون أو الكاميرا لأول مرة، يطلب التطبيق الصلاحيات مباشرة من النظام."
    override val guideStartButton = "يلا نبدأ!"
    override val clockHubTitle = "الساعة"
    override val clockTabAlarms = "المنبهات"
    override val clockTabTimer = "المؤقت"
    override val clockAddAlarm = "إضافة منبه"
    override val clockEditAlarm = "تعديل المنبه"
    override val clockAlarmLabelHint = "اسم المنبه (مثل: استيقاظ، دواء، اجتماع)"
    override val clockAlarmOneTime = "مرة واحدة"
    override val clockAlarmEveryDay = "كل يوم"
    override val clockAlarmVibrate = "الاهتزاز"
    override val clockAlarmGradualVolume = "رفع الصوت تدريجياً"
    override val clockAlarmSnoozeCount = "عدد مرات الغفوة"
    override val clockAlarmSnoozeUnlimited = "بلا حد"
    override val clockAlarmSkipNext = "تخطي القادم"
    override val clockAlarmSkippedNext = "تم تخطي القادم"
    override val clockAlarmLinkHabit = "ربط بعادة (اختياري)"
    override val clockAlarmNoLinkedHabit = "منبه مستقل (بدون عادة)"
    override val clockAlarmStandaloneBadge = "منبه مستقل"
    override val clockAlarmHabitBadge = "منبه عادة"
    override val clockStandaloneAlarmsSection = "المنبهات المستقلة"
    override val clockHabitAlarmsSection = "منبهات العادات"
    override val clockNoAlarmsTitle = "لا توجد منبهات بعد"
    override val clockNoAlarmsSubtitle = "اضغط على + لإضافة منبه جديد يعمل حتى مع قفل الشاشة."
    override val clockTimerHours = "ساعة"
    override val clockTimerMinutes = "دقيقة"
    override val clockTimerSeconds = "ثانية"
    override val clockTimerLabelHint = "تسمية المؤقت (مثل: دراسة، طبخ، استراحة)"
    override val clockTimerStart = "ابدأ"
    override val clockTimerPause = "إيقاف مؤقت"
    override val clockTimerResume = "استكمال"
    override val clockTimerReset = "إعادة"
    override val clockTimerPlusOneMin = "+1 دقيقة"
    override val clockTimerEndsAt = "ينتهي عند"
    override val clockTimerFinishedTitle = "انتهى المؤقت!"
    override val clockTimerPresetsTitle = "أوقات سريعة محفوظة"
    override val clockTimerActiveTitle = "المؤقتات النشطة"
    override val share = "مشاركة"
    override val selectMode = "تحديد"
    override val selectAll = "تحديد الكل"
    override val clearSelection = "إلغاء التحديد"
    override val shareSelected = "مشاركة المحدد"
    override val shareNoValidFiles = "لم يتم العثور على ملفات صالحة للمشاركة على الجهاز."
    override val shareSkippedMissingFormat = "تم تخطي %d ملف غير موجود على الجهاز."
    override val selectedCountFormat = "تم تحديد %d"
    override val playbackSpeedLabel = "سرعة التشغيل"
    override val timerDefaultName = "مؤقت"
    override val cloudSyncNowButton = "مزامنة الآن"
    override val cloudSyncingStatus = "جارٍ المزامنة…"
    override val cloudSyncIdleStatus = "متزامن"
    override val cloudSyncErrorPrefix = "تعذّرت المزامنة"
    override val cloudLastSyncedFormat = "آخر مزامنة: %s"
    override val cloudNeverSynced = "لم تتم المزامنة بعد"
    override val cloudWifiOnlyMediaToggle = "مزامنة الصور والتسجيلات عبر Wi-Fi فقط"
    override val cloudWifiOnlyMediaDesc = "يوفر باقة الإنترنت عند رفع أو تنزيل الملفات المقطّعة."
    override val cloudMediaSyncToggle = "مزامنة ملفات الصوت والصور سحابياً"
    override val cloudMediaSyncDesc = "يقطّع الملفات إلى أجزاء 512 KiB ويجمعها على الأجهزة الأخرى."
    override val cloudMediaStatusSynced = "متزامن"
    override val cloudMediaStatusCloudOnly = "في السحابة"
    override val cloudMediaStatusUploadingFormat = "رفع %d/%d"
    override val cloudMediaStatusDownloadingFormat = "تنزيل %d/%d"
    override val cloudMediaStatusError = "فشلت المزامنة"
    override val cloudMediaStatusTooLarge = "أكبر من 15MB"
    override val cloudMediaTapToDownload = "تنزيل"
    override val cloudMediaRetry = "إعادة المحاولة"
    override val cloudRemoteAlarmToggle = "إيقاف المنبهات عن بُعد"
    override val cloudRemoteAlarmDesc = "يتيح إيقاف أو تأجيل المنبهات التي ترن على جهاز آخر بنفس الحساب."
    override val remoteAlarmBannerTitleFormat = "منبه «%s» يرن الآن على جهاز آخر"
    override val remoteTimerBannerTitleFormat = "مؤقت «%s» انتهى ويرن على جهاز آخر"
    override val remoteAlarmStopBtn = "إيقاف"
    override val remoteAlarmSnoozeBtn = "تأجيل"
    override val remoteAlarmDoneBtn = "تم"
    override val remoteAlarmSendingAction = "جارٍ الإرسال…"
    override val remoteAlarmStoppedFromOther = "تم إيقاف المنبه من جهازك الآخر"
    override val remoteAlarmSnoozedFromOther = "تم تأجيل المنبه من جهازك الآخر"
    override val remoteAlarmDoneFromOther = "تم تسجيل الإنجاز من جهازك الآخر"
    override val cloudFullResyncButton = "مزامنة كاملة"
    override val alarmImgRotate = "تدوير"
    override val alarmImgFlip = "قلب"
    override val alarmImgCrop = "قص"
    override val alarmImgReplace = "تغيير"
    override val alarmImgRemove = "إزالة"
    override val fontStyleSectionTitle = "نوع الخط"
    override val fontStyleArtisticLabel = "حديث (Cool Jazz / Bustani)"
    override val fontStyleArtisticDesc = "خط ودود ومرن للنصوص والأرقام"
    override val fontStyleClassicLabel = "كلاسيكي (Cairo)"
    override val fontStyleClassicDesc = "الخط الافتراضي السابق للتطبيق"
    override val monthNames = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )
    override val weekdayShortIso = listOf("ن", "ث", "ر", "خ", "ج", "س", "ح")
    override val weekdayFullIso = listOf(
        "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد"
    )
}

object GermanStrings : AppStrings {
    override val language = AppLanguage.DE
    override val appName = "Adaty"
    override val navHome = "Start"
    override val navCalendar = "Kalender"
    override val navMonth = "Monat"
    override val navDay = "Tag"
    override val navHabits = "Gewohnheiten"
    override val navSettings = "Einstellungen"
    override val today = "Heute"
    override val save = "Speichern"
    override val cancel = "Abbrechen"
    override val delete = "Löschen"
    override val edit = "Bearbeiten"
    override val add = "Hinzufügen"
    override val undo = "Rückgängig"
    override val confirm = "Bestätigen"
    override val done = "Erledigt"
    override val close = "Schließen"
    override val archive = "Archivieren"
    override val unarchive = "Wiederherstellen"
    override val active = "Aktiv"
    override val archived = "Archiviert"
    override val moveUp = "Nach oben"
    override val moveDown = "Nach unten"
    override val optional = "Optional"
    override val none = "Keine"
    override val weekShort = "KW"
    override val monthPickerTitle = "Monat & Tage wählen"
    override val goodDay = "Guter Tag"
    override val mixedDay = "Gemischter Tag"
    override val badDay = "Schwacher Tag"
    override val noHabitsDay = "Keine Gewohnheiten"
    override val monthGoals = "Monatsziele"
    override val weekGoals = "Wochenziele"
    override val quarterGoals = "3 Monate"
    override val yearGoals = "Jahr"
    override val customGoals = "Eigene"
    override val quarterShort = "Q"
    override val goalsHubTitle = "Ziele-Hub"
    override val addDetailedGoal = "Neues Ziel"
    override val goalScopeLabel = "Zeitraum"
    override val goalCategoryLabel = "Bereich / Projekt (optional)"
    override val goalCategoryPlaceholder = "z. B. Gesundheit, Arbeit, Lernen..."
    override val goalCategoryPresets = listOf("Gesundheit", "Arbeit", "Lernen", "Finanzen", "Persönlich")
    override val goalDeadlineLabel = "Zieldatum (optional)"
    override val goalDeadlinePreset14d = "+14 Tage"
    override val goalDeadlinePreset1m = "+1 Monat"
    override val goalDeadlinePreset3m = "+3 Monate"
    override val goalDeadlinePreset6m = "+6 Monate"
    override val goalDeadlinePreset1y = "+1 Jahr"
    override val goalDaysLeftPrefix = "Noch"
    override val goalOverdueLabel = "Überfällig"
    override val goalDueTodayLabel = "Heute fällig"
    override val todayHabitsSectionTitle = "Heutige Gewohnheiten"
    override val goalsEmptyHint = "Noch keine Ziele — tippe eins ein und drücke Enter"
    override val addGoalPlaceholder = "Schnell Ziel hinzufügen..."
    override val carryOverBannerTitle = "Offene Ziele aus dem vorherigen Zeitraum"
    override val carryOverAction = "Übernehmen"
    override val carryOverConfirmTitle = "Offene Ziele übernehmen?"
    override val carryOverConfirmBody = "Unerledigte Ziele werden in diesen Zeitraum kopiert."
    override val linkToParentGoal = "Mit übergeordnetem Ziel verknüpfen"
    override val unlinkGoal = "Verknüpfung lösen"
    override val selectParentGoal = "Übergeordnetes Ziel wählen"
    override val goalDeletedUndo = "Ziel gelöscht"
    override val weekTitlePrefix = "KW"
    override val openWeekDetails = "Woche öffnen"
    override val back = "Zurück"
    override val habitsDoneOf = "von"
    override val dayNoteTitle = "Tagesnotiz"
    override val dayNotePlaceholder = "Notizen oder Gedanken zum Tag..."
    override val dayHubTitle = "Fotos, Audio & Wecker"
    override val dayHubSubtitle = "Tagesfotos, Aufnahmen und Erinnerungen"
    override val dayPhotosTitle = "Tagesfotos"
    override val dayAlarmsSectionTitle = "Wecker & Erinnerungen"
    override val dayAlarmsEmptyHint = "Keine aktiven Erinnerungen für diesen Tag."
    override val openClockAlarmsButton = "Alle Wecker verwalten"
    override val addHabitToDay = "Gewohnheit für diesen Tag"
    override val noHabitsForDayTitle = "Noch nichts geplant!"
    override val noHabitsForDaySubtitle = "Füge deine erste Gewohnheit für einen Tagesabschnitt hinzu."
    override val habitCheckedUndo = "Als erledigt markiert"
    override val habitUncheckedUndo = "Markierung entfernt"
    override val customNumberLabel = "Eigene Zahl"
    override val clearValue = "Wert löschen"
    override val targetLabel = "Ziel"
    override val editPresets = "Vorgaben bearbeiten"
    override val habitsManagerTitle = "Gewohnheiten"
    override val addHabit = "Neue Gewohnheit"
    override val editHabit = "Gewohnheit bearbeiten"
    override val habitNameLabel = "Name der Gewohnheit"
    override val habitTypeLabel = "Typ"
    override val habitTypeCheck = "Abhaken"
    override val habitTypeNumber = "Zahl (z. B. Liegestütze)"
    override val habitSlotLabel = "Tagesabschnitt"
    override val habitScopeLabel = "Gilt für"
    override val scopeDayOnly = "Nur diesen Tag"
    override val scopeFromDate = "Ab diesem Tag"
    override val scopeAllMonth = "Jeden Tag im Monat"
    override val habitIconLabel = "Symbol"
    override val habitColorLabel = "Farbe"
    override val targetValueLabel = "Tagesziel (optional)"
    override val presetsLabel = "Schnellwerte (kommagetrennt)"
    override val presetsHint = "z. B. 5, 10, 15, 20, 30"
    override val deleteHabitConfirmTitle = "Gewohnheit löschen?"
    override val deleteHabitConfirmBody = "Die Gewohnheit, Einträge und ihr Wecker werden dauerhaft gelöscht."
    override val noHabitsYetTitle = "Noch keine Gewohnheiten"
    override val noHabitsYetSubtitle = "Tippe auf +, um deine Gewohnheiten anzulegen."
    override val enableAlarm = "Wecker aktivieren"
    override val alarmTimeLabel = "Weckzeit"
    override val repeatDaysLabel = "Wiederholen an"
    override val snoozeLabel = "Schlummern"
    override val minutesShort = "Min"
    override val soundOptionLabel = "Weckton"
    override val soundSystem = "Systemton"
    override val pickSystemRingtone = "Systemton wählen"
    override val defaultSystemRingtone = "Standard-Weckton"
    override val soundFile = "Audiodatei"
    override val soundRecording = "Aufnahme"
    override val pickAudioFile = "Audiodatei wählen"
    override val selectedAudioFile = "Audiodatei gewählt"
    override val recordCustomSound = "Ton aufnehmen"
    override val stopRecording = "Aufnahme stoppen"
    override val playPreview = "Anhören"
    override val stopPreview = "Stopp"
    override val recordedSoundReady = "Aufnahme bereit"
    override val alarmBackgroundLabel = "Wecker-Hintergrundbild"
    override val pickBackgroundImage = "Bild aus Galerie"
    override val useDefaultBackground = "Standard-Bild"
    override val customImageSelected = "Eigenes Bild gewählt"
    override val alarmActionDone = "Erledigt"
    override val alarmActionSnooze = "Schlummern"
    override val alarmActionDismiss = "Schließen"
    override val alarmHabitActionHint = "Schließen = Verpasst • Erledigt = Abgehakt"
    override val alarmTitleFallback = "Zeit für deine Gewohnheit!"
    override val alarmRingingSubtitle = "Adaty Wecker"
    override val testAlarmButton = "Wecker testen (in 5 Sek.)"
    override val testAlarmScheduled = "Test-Wecker klingelt in 5 Sekunden — sperre ruhig den Bildschirm!"
    override val testAlarmHabitName = "Adaty Test-Wecker"
    override val micPermissionNeeded = "Mikrofon-Berechtigung wird für eigene Wecktöne benötigt."
    override val slotDefaultStart = "Tagesbeginn"
    override val slotDefaultMidday = "Mittag"
    override val slotDefaultEnd = "Tagesende"
    override val settingsTitle = "Einstellungen"
    override val sleepSection = "Schlaf- & Aufwachzeit"
    override val sleepTimeLabel = "Schlafenszeit"
    override val wakeTimeLabel = "Aufwachzeit"
    override val differentPerWeekday = "Je Wochentag unterschiedlich"
    override val slotsSection = "Tagesabschnitte"
    override val addSlot = "Abschnitt hinzufügen"
    override val editSlot = "Abschnitt bearbeiten"
    override val slotNameLabel = "Name"
    override val slotTimeLabel = "Uhrzeit"
    override val deleteSlotConfirmTitle = "Abschnitt löschen?"
    override val deleteSlotConfirmBody = "Gewohnheiten darin werden in den ersten Abschnitt verschoben."
    override val cantDeleteLastSlot = "Mindestens ein Abschnitt muss bleiben."
    override val permissionsSection = "Wecker-Berechtigungen"
    override val permNotificationsTitle = "Benachrichtigungen"
    override val permNotificationsDesc = "Erforderlich für Wecker-Hinweise."
    override val permExactAlarmTitle = "Exakte Wecker"
    override val permExactAlarmDesc = "Lässt Wecker punktgenau klingeln, auch im Energiesparmodus."
    override val permFullScreenTitle = "Vollbild auf Sperrbildschirm"
    override val permFullScreenDesc = "Zeigt den Wecker mit Bild und Tasten über dem Sperrbildschirm."
    override val permMicTitle = "Mikrofon (optional)"
    override val permMicDesc = "Nur nötig, wenn du einen eigenen Weckton aufnimmst."
    override val permBatteryTitle = "Akku-Optimierung aus"
    override val permBatteryDesc = "Verhindert, dass Android Wecker im Hintergrund stoppt."
    override val statusGranted = "Aktiv"
    override val statusActionNeeded = "Einrichten"
    override val grantButton = "Erlauben"
    override val openSettingsButton = "Öffnen"
    override val cloudAccountSection = "Google-Konto & Sync"
    override val cloudStatusConnected = "Verbunden"
    override val cloudStatusLocalOnly = "Nur lokal"
    override val cloudSignInDesc = "Melde dich mit Google an, um Gewohnheiten, Ziele und Wecker zwischen deinen Geräten zu synchronisieren. Ohne Anmeldung bleibt alles lokal."
    override val cloudSignInGoogleButton = "Mit Google anmelden"
    override val cloudSigningIn = "Anmeldung läuft…"
    override val cloudSignOutButton = "Abmelden"
    override val cloudSignOutConfirmTitle = "Abmelden?"
    override val cloudSignOutConfirmBody = "Die Cloud-Synchronisation wird auf diesem Gerät gestoppt. Deine lokalen Daten bleiben erhalten."
    override val cloudSignInErrorPrefix = "Anmeldung fehlgeschlagen"
    override val cloudFreePlanNote = "Synchronisiert Daten, Einstellungen, Sprachnotizen & Fotos (512-KiB-Chunks) sowie Remote-Wecker über Firestore."
    override val calViewAgenda = "Terminübersicht"
    override val calViewDay = "Tag"
    override val calViewThreeDay = "3 Tage"
    override val calViewWeek = "Woche"
    override val calViewMonth = "Monat"
    override val calAllDayLabel = "Ganztägig"
    override val calSleepHiddenLabel = "Schlafzeit ausgeblendet & gesperrt"
    override val calNoEventsUpcoming = "Keine Gewohnheiten in den nächsten Tagen geplant."
    override val calMenuTitle = "Kalenderansicht"
    override val calAddAtHourHint = "Tippe auf eine freie Stunde für eine neue Gewohnheit"
    override val calRescheduledToast = "Verschoben auf %s"
    override val calDropSleepBlocked = "Ablegen in der Schlafzeit gesperrt"
    override val habitAllDayLabel = "Ganztägig"
    override val habitStartTimeLabel = "Startzeit"
    override val habitEndTimeLabel = "Endzeit"
    override val habitDurationLabel = "Dauer"
    override val habitSleepConflictWarning = "Diese Zeit liegt in der gesperrten Schlafzeit. Ändere zuerst die Schlafenszeit in den Einstellungen."
    override val habitEndAfterStartWarning = "Die Endzeit muss nach der Startzeit liegen."
    override val habitAppearanceLabel = "Farbe & Symbol"
    override val habitTimeDurationLabel = "Zeit & Dauer"
    override val habitAlarmMediaLabel = "Wecker & Medien"
    override val habitAutoSlotPrefix = "Automatisch"
    override val habitAlarmOffLabel = "Aus"
    override val habitAlarmOnLabel = "Aktiv"
    override val repeatSectionLabel = "Wiederholung"
    override val repeatOnce = "Einmalig"
    override val repeatDaily = "Täglich"
    override val repeatWeekly = "Wöchentlich"
    override val repeatMonthly = "Monatlich"
    override val repeatYearly = "Jährlich"
    override val repeatCustom = "Benutzerdefiniert…"
    override val repeatCustomTitle = "Benutzerdefinierte Wiederholung"
    override val repeatEveryLabel = "Wiederholen alle"
    override val repeatUnitDays = "Tag(e)"
    override val repeatUnitWeeks = "Woche(n)"
    override val repeatUnitMonths = "Monat(e)"
    override val repeatUnitYears = "Jahr(e)"
    override val repeatOnWeekdays = "Wiederholung an"
    override val repeatEndsLabel = "Endet"
    override val repeatEndsNever = "Nie"
    override val repeatEndsOnDate = "Am"
    override val repeatEndsAfter = "Nach"
    override val repeatPickEndDate = "Datum wählen"
    override val repeatOccurrencesUnit = "Mal"
    override val repeatDone = "Fertig"
    override val repeatUntilPrefix = "bis"
    override val recurringDeleteTitle = "Wiederkehrende Gewohnheit löschen"
    override val recurringEditTitle = "Wiederkehrende Gewohnheit ändern"
    override val recurringScopeThisOnly = "Diesen Termin"
    override val recurringScopeThisOnlyHint = "Überspringt nur diesen Tag. Alle anderen Tage bleiben wiederholt; Erinnerung & verknüpfter Wecker bleiben heute stumm."
    override val recurringScopeThisAndFollowing = "Diesen Termin und alle folgenden"
    override val recurringScopeAll = "Alle Termine"
    override val habitDeletedThisDayUndo = "Nur für diesen Tag entfernt"
    override val habitDeletedSeriesUndo = "Gewohnheit gelöscht"
    override val habitQuickActionsTitle = "Gewohnheitsoptionen"
    override val habitDeleteThisDayAction = "Nur für diesen Tag löschen"
    override val habitDeleteFollowingAction = "Diesen und alle folgenden Tage löschen"
    override val habitDeleteAllAction = "Gewohnheit vollständig löschen"
    override fun repeatEveryNDays(n: Int) = "Alle $n Tage"
    override fun repeatEveryNWeeks(n: Int) = "Alle $n Wochen"
    override fun repeatEveryNMonths(n: Int) = "Alle $n Monate"
    override fun repeatEveryNYears(n: Int) = "Alle $n Jahre"
    override fun repeatMonthlyDayLabel(day: Int) = "Am $day."
    override fun repeatMonthlyOrdinalLabel(ordinal: Int, weekdayName: String): String {
        val ord = if (ordinal >= 5) "Letzten" else "$ordinal."
        return "$ord $weekdayName"
    }
    override fun repeatCountSuffix(count: Int) = "$count Mal"
    override val voiceHoldReleaseHint = "Gedrückt halten — loslassen zum Speichern"
    override val voiceRecordingReleaseNow = "Aufnahme läuft… loslassen zum Speichern"
    override val voiceSlideToCancel = "Zum Abbrechen wischen"
    override val voiceStopAndSave = "Speichern"
    override val voiceCancelRecording = "Abbrechen"
    override val voiceRecordingsTitle = "Sprachnotizen des Tages"
    override val voiceRenameTitle = "Aufnahme umbenennen"
    override val voiceDeleteConfirmTitle = "Sprachnotiz löschen?"
    override val voiceDeleteConfirmBody = "Die Audiodatei wird dauerhaft gelöscht."
    override val voiceDefaultTitlePrefix = "Sprachnotiz"
    override val voiceNotificationTitle = "Sprachnotiz wird aufgenommen"
    override val voiceNotificationBody = "Adaty nimmt auf — tippen zum Beenden"
    override val voiceSavedMessage = "Sprachnotiz für heute gespeichert"
    override val voiceCancelledMessage = "Aufnahme abgebrochen"
    override val voiceSlideToLock = "Hoch / rechts ziehen zum Sperren"
    override val voiceLockedStatus = "Gesperrt — ✓ zum Speichern"
    override val voiceSlideForCamera = "Links ziehen für Kamera"
    override val quickCameraTitle = "Schnellfoto 1:1"
    override val quickCameraHint = "Ohne Zoom — sofort aufnehmen"
    override val quickCameraRetake = "Nochmal"
    override val quickCameraSave = "Speichern"
    override val quickCameraSaved = "Foto für heute gespeichert"
    override val quickCameraPermissionNeeded = "Kamerazugriff für Schnellfoto erforderlich"
    override val quickCameraCaptureError = "Aufnahme fehlgeschlagen, bitte erneut versuchen"
    override val quickCameraShort = "Kamera"
    override val voiceLockShort = "Sperren"
    override val quickCameraSwitchLens = "Kamera wechseln"
    override val timelineHoursShort = "Std."
    override val timelineMinutesShort = "Min."
    override val timelineDoneForToday = "Schlafenszeit"
    override val timelineOverrunContentDescFormat = "Schlafenszeit überschritten um %s"
    override val widgetNoHabitsToday = "Keine Gewohnheiten heute — tippe +"
    override val widgetNoGoals = "Noch keine Ziele"
    override val habitMissedLabel = "Nicht erledigt"
    override val widgetDayFinishedMsg = "Alle Aufgaben für heute erledigt!"
    override val widgetDayWrapUpMsg = "Heutige Liste beendet"
    override val widgetOpenApp = "App öffnen"
    override val streakDaysUnit = "Tage"
    override val streakFreezesLeft = "Eis-Schutz diesen Monat"
    override val streakManualFreezeBtn = "Serie einfrieren"
    override val streakManualFreezeApplied = "Serie für heute eingefroren & geschützt ❄️"
    override val streakNoFreezesLeft = "Kein Eis-Schutz übrig — 3 perfekte Tage (100%) bringen +1!"
    override val streakMilestoneTitle = "Meilenstein erreicht!"
    override val mascotMsgPerfectDay = "100% geschafft! Deine Flamme lodert 🔥"
    override val mascotMsgProud = "Starker Tag heute — bleib dran!"
    override val mascotMsgHappy = "Guter Start, Schritt für Schritt!"
    override val mascotMsgSleepy = "Bald Schlafenszeit — ruh dich gut aus 🌙"
    override val mascotMsgWorried = "Deine Serie ist in Gefahr — rette sie noch heute!"
    override val mascotMsgFrozen = "Keine Sorge! Eis-Schutz hält deine Serie sicher ❄️"
    override val mascotMsgMelting = "Das Eis ist geschmolzen — die Flamme brennt wieder!"
    override val statsTitle = "Statistik & Analyse"
    override val statsOpenButton = "Statistik"
    override val statsOverallRate = "Monatliche Quote"
    override val statsDailyChartTitle = "Monatskurve"
    override val statsDailyChartSubtitle = "Dein täglicher Fortschritt (Skala 2 bis 18)"
    override val statsGoalRingsTitle = "Ziel-Fortschritt"
    override val statsBestDays = "Stärkste Tage"
    override val statsWorstDays = "Schwächste Tage"
    override val statsTapBadDayHint = "Tippe auf einen schwachen Tag für Notiz & Sprachnotizen"
    override val statsBestHabits = "Top-Gewohnheiten"
    override val statsWeakHabits = "Braucht mehr Fokus"
    override val statsLongestStreaks = "Längste Serien"
    override val statsWeakPeriods = "Leistung je Tagesabschnitt"
    override val statsWeekdaysTitle = "Leistung je Wochentag"
    override val statsConclusionsTitle = "Kurzes Fazit"
    override val statsNoDataYet = "Hake ein paar Tage ab, damit deine Monatsanalyse erscheint."
    override val statsBadDayDetailTitle = "Details zum schwachen Tag"
    override val statsNoNoteForDay = "Keine geschriebene Notiz an diesem Tag."
    override val statsNoVoiceForDay = "Keine Sprachnotizen an diesem Tag."
    override val statsOpenFullDay = "Tag öffnen"
    override val exportSectionTitle = "Export & Teilen"
    override val exportScopeAll = "Alle Daten"
    override val exportScopeMonth = "Dieser Monat"
    override val exportScopeLast30 = "Letzte 30 Tage"
    override val exportZipButton = "ZIP-Paket exportieren"
    override val copyForAiButton = "Für KI kopieren (ChatGPT / Claude)"
    override val copyForAiSuccess = "Kopiert! Direkt in ChatGPT oder Claude einfügen"
    override val exportErrorMsg = "Export fehlgeschlagen — bitte erneut versuchen."
    override val backupSectionTitle = "Backup & Wiederherstellung"
    override val backupCreateButton = "Vollständiges Backup speichern"
    override val backupRestoreButton = "Aus Backup wiederherstellen"
    override val backupRestoreConfirmTitle = "Backup wiederherstellen?"
    override val backupRestoreConfirmBody = "Alle aktuellen Daten werden durch die Backup-Datei ersetzt (Gewohnheiten, Verlauf, Ziele, Sprachnotizen und Wecker)."
    override val backupSuccessMsg = "Vollständiges Backup erfolgreich gespeichert ✅"
    override val restoreSuccessMsg = "Alle Daten erfolgreich wiederhergestellt ✅"
    override val backupErrorMsg = "Ungültige Datei oder Fehler beim Vorgang."
    override val nightlySummarySection = "Abend-Zusammenfassung"
    override val nightlySummaryToggle = "Tägliche Abend-Benachrichtigung"
    override val nightlySummaryTime = "Uhrzeit der Zusammenfassung"
    override val nightlyNotifTitle = "Dein Tag in Adaty"
    override val nightlyNotifBodyPrefix = "Heute erledigt:"
    override val nightlyNotifEmptyBody = "Schau kurz in Adaty vorbei und plane morgen!"
    override val copyLastMonthButton = "Letzten Monat kopieren"
    override val copyLastMonthTitle = "Vorherigen Monat übernehmen?"
    override val copyLastMonthBody = "Monats-Gewohnheiten und Monatsziele vom Vormonat werden ohne Duplikate kopiert."
    override val copyLastMonthSuccess = "Gewohnheiten & Ziele vom Vormonat übernommen ✅"
    override val copyLastMonthNothing = "Keine neuen Gewohnheiten oder Ziele zum Kopieren gefunden."
    override val guideWelcomeTitle = "Willkommen bei Adaty 🔥"
    override val guideWelcomeSubtitle = "Dein lokaler Gewohnheits-Begleiter — 100% offline auf deinem Gerät."
    override val guideStep1Title = "1. Monatskalender & Ziele"
    override val guideStep1Body = "Sieh gute, gemischte und schwache Tage auf einen Blick und tippe auf Wochen oder Tage für Details."
    override val guideStep2Title = "2. Echte Wecker & Sprachnotizen"
    override val guideStep2Body = "Stelle echte Wecker mit eigenem Ton/Bild ein und halte den Mikrofon-Knopf unten gedrückt für schnelle Sprachnotizen."
    override val guideStep3Title = "3. Flammen, Eis-Schutz & Analyse"
    override val guideStep3Body = "Serien lassen deine Flamme wachsen, Eis schützt bei Pausen, und in der Statistik kannst du alles als ZIP oder für KI exportieren."
    override val guideStep4Title = "4. Tipp für zuverlässige Wecker"
    override val guideStep4Body = "Berechtigungen für Wecker, Mikrofon oder Kamera werden erst direkt bei Bedarf vom System angefragt."
    override val guideStartButton = "Los geht's!"
    override val clockHubTitle = "Uhr"
    override val clockTabAlarms = "Wecker"
    override val clockTabTimer = "Timer"
    override val clockAddAlarm = "Wecker hinzufügen"
    override val clockEditAlarm = "Wecker bearbeiten"
    override val clockAlarmLabelHint = "Bezeichnung (z. B. Aufstehen, Medizin)"
    override val clockAlarmOneTime = "Einmalig"
    override val clockAlarmEveryDay = "Täglich"
    override val clockAlarmVibrate = "Vibration"
    override val clockAlarmGradualVolume = "Sanft ansteigend"
    override val clockAlarmSnoozeCount = "Schlummer-Anzahl"
    override val clockAlarmSnoozeUnlimited = "Unbegrenzt"
    override val clockAlarmSkipNext = "Nächsten überspringen"
    override val clockAlarmSkippedNext = "Nächster übersprungen"
    override val clockAlarmLinkHabit = "Mit Gewohnheit verknüpfen (optional)"
    override val clockAlarmNoLinkedHabit = "Eigenständiger Wecker"
    override val clockAlarmStandaloneBadge = "Wecker"
    override val clockAlarmHabitBadge = "Gewohnheit"
    override val clockStandaloneAlarmsSection = "Eigene Wecker"
    override val clockHabitAlarmsSection = "Gewohnheits-Wecker"
    override val clockNoAlarmsTitle = "Noch keine Wecker"
    override val clockNoAlarmsSubtitle = "Tippe auf +, um einen zuverlässigen 24h-Wecker anzulegen."
    override val clockTimerHours = "Std"
    override val clockTimerMinutes = "Min"
    override val clockTimerSeconds = "Sek"
    override val clockTimerLabelHint = "Timer-Name (z. B. Lernen, Kochen)"
    override val clockTimerStart = "Start"
    override val clockTimerPause = "Pause"
    override val clockTimerResume = "Weiter"
    override val clockTimerReset = "Zurücksetzen"
    override val clockTimerPlusOneMin = "+1 Min"
    override val clockTimerEndsAt = "Endet um"
    override val clockTimerFinishedTitle = "Timer abgelaufen!"
    override val clockTimerPresetsTitle = "Gespeicherte Vorlagen"
    override val clockTimerActiveTitle = "Aktive Timer"
    override val share = "Teilen"
    override val selectMode = "Auswählen"
    override val selectAll = "Alle"
    override val clearSelection = "Auswahl aufheben"
    override val shareSelected = "Auswahl teilen"
    override val shareNoValidFiles = "Keine gültigen lokalen Dateien zum Teilen gefunden."
    override val shareSkippedMissingFormat = "%d fehlende Datei(en) übersprungen."
    override val selectedCountFormat = "%d ausgewählt"
    override val playbackSpeedLabel = "Tempo"
    override val timerDefaultName = "Timer"
    override val cloudSyncNowButton = "Jetzt synchronisieren"
    override val cloudSyncingStatus = "Synchronisiere…"
    override val cloudSyncIdleStatus = "Synchronisiert"
    override val cloudSyncErrorPrefix = "Sync-Fehler"
    override val cloudLastSyncedFormat = "Zuletzt: %s"
    override val cloudNeverSynced = "Noch nicht synchronisiert"
    override val cloudWifiOnlyMediaToggle = "Medien nur über WLAN synchronisieren"
    override val cloudWifiOnlyMediaDesc = "Spart mobile Daten beim Hoch- und Herunterladen von Chunks."
    override val cloudMediaSyncToggle = "Sprachnotizen & Fotos in Cloud sichern"
    override val cloudMediaSyncDesc = "Teilt Dateien in 512-KiB-Blöcke und setzt sie auf anderen Geräten zusammen."
    override val cloudMediaStatusSynced = "Synchronisiert"
    override val cloudMediaStatusCloudOnly = "In der Cloud"
    override val cloudMediaStatusUploadingFormat = "Upload %d/%d"
    override val cloudMediaStatusDownloadingFormat = "Download %d/%d"
    override val cloudMediaStatusError = "Sync fehlgeschlagen"
    override val cloudMediaStatusTooLarge = "Über 15 MB"
    override val cloudMediaTapToDownload = "Laden"
    override val cloudMediaRetry = "Erneut"
    override val cloudRemoteAlarmToggle = "Wecker aus der Ferne steuern"
    override val cloudRemoteAlarmDesc = "Stoppt oder schlummern Wecker, die auf einem anderen Gerät klingeln."
    override val remoteAlarmBannerTitleFormat = "Wecker „%s“ klingelt auf einem anderen Gerät"
    override val remoteTimerBannerTitleFormat = "Timer „%s“ klingelt auf einem anderen Gerät"
    override val remoteAlarmStopBtn = "Stopp"
    override val remoteAlarmSnoozeBtn = "Schlummern"
    override val remoteAlarmDoneBtn = "Erledigt"
    override val remoteAlarmSendingAction = "Wird gesendet…"
    override val remoteAlarmStoppedFromOther = "Wecker wurde auf deinem anderen Gerät gestoppt"
    override val remoteAlarmSnoozedFromOther = "Wecker wurde auf deinem anderen Gerät geschlummert"
    override val remoteAlarmDoneFromOther = "Auf dem anderen Gerät als erledigt markiert"
    override val cloudFullResyncButton = "Vollständiger Sync"
    override val alarmImgRotate = "Drehen"
    override val alarmImgFlip = "Spiegeln"
    override val alarmImgCrop = "Zuschneiden"
    override val alarmImgReplace = "Ersetzen"
    override val alarmImgRemove = "Entfernen"
    override val fontStyleSectionTitle = "Schriftart"
    override val fontStyleArtisticLabel = "Modern (Cool Jazz / Bustani)"
    override val fontStyleArtisticDesc = "Rundlich & freundlich für Text & Zahlen"
    override val fontStyleClassicLabel = "Klassisch (Cairo)"
    override val fontStyleClassicDesc = "Vorherige Standard-Schriftart"
    override val monthNames = listOf(
        "Januar", "Februar", "März", "April", "Mai", "Juni",
        "Juli", "August", "September", "Oktober", "November", "Dezember"
    )
    override val weekdayShortIso = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    override val weekdayFullIso = listOf(
        "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"
    )
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.AR -> ArabicStrings
    AppLanguage.DE -> GermanStrings
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { GermanStrings }
