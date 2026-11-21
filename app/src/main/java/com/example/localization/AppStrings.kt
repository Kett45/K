package com.example.localization

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.AppLanguage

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
    val yes: String
    val no: String

    // Month Screen
    val weekShort: String
    val monthPickerTitle: String
    val goodDay: String
    val mixedDay: String
    val badDay: String
    val noHabitsDay: String
    val monthGoals: String
    val weekGoals: String
    val dayGoals: String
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
    val goalOptions: String

    // Week Screen
    val weekTitlePrefix: String
    val thisWeekGoals: String
    val openWeekDetails: String
    val back: String
    val habitsDoneOf: String

    // Day Screen
    val dayScoreLabel: String
    val dayNoteTitle: String
    val dayNotePlaceholder: String
    val addHabitToDay: String
    val noHabitsForDayTitle: String
    val noHabitsForDaySubtitle: String
    val habitCheckedUndo: String
    val habitUncheckedUndo: String
    val numberChooserTitle: String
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
    val reminderSectionTitle: String
    val enableAlarm: String
    val alarmTimeLabel: String
    val repeatDaysLabel: String
    val snoozeLabel: String
    val minutesShort: String
    val soundOptionLabel: String
    val soundSystem: String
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
    val languageSection: String
    val languageArabic: String
    val languageGerman: String
    val themeSection: String
    val themeSystem: String
    val themeLight: String
    val themeDark: String
    val calendarSection: String
    val firstDayOfWeekLabel: String
    val firstDayAuto: String
    val firstDaySaturday: String
    val firstDayMonday: String
    val dayGoalsPositionLabel: String
    val positionAboveHabits: String
    val positionBelowHabits: String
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

    // Part 2: Voice notes
    val voiceHoldToRecordHint: String
    val voiceHoldReleaseHint: String
    val voiceRecordingReleaseNow: String
    val voiceSlideToCancel: String
    val voiceSlideUpToLock: String
    val voiceLockedRecording: String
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

    // Part 2: Day Timeline
    val timelineTitle: String
    val timelinePassedLabel: String
    val timelineRemainingLabel: String
    val timelineSleepLabel: String
    val timelineAwakeLabel: String
    val timelineHoursShort: String
    val timelineMinutesShort: String
    val timelineDoneForToday: String

    // Part 2: Widgets
    val widgetTodayHabitsTitle: String
    val widgetNoHabitsToday: String
    val widgetNoGoals: String
    val widgetTapToOpen: String

    // Part 3: Streaks, Freezes & Mascot
    val streakDaysUnit: String
    val streakFreezesLeft: String
    val streakFrozenLabel: String
    val streakMeltingLabel: String
    val streakAtRiskLabel: String
    val streakEmberLabel: String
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
    val freezeSectionTitle: String
    val freezeModeHybrid: String
    val freezeModeHybridDesc: String
    val freezeModeMonthly: String
    val freezeModeMonthlyDesc: String
    val freezeModeManual: String
    val freezeModeManualDesc: String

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
    val guideSectionTitle: String
    val guideOpenButton: String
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
    override val yes = "نعم"
    override val no = "لا"
    override val weekShort = "أ"
    override val monthPickerTitle = "اختيار الشهر والأيام"
    override val goodDay = "يوم ممتاز"
    override val mixedDay = "يوم متوسط"
    override val badDay = "يوم ضعيف"
    override val noHabitsDay = "لا توجد عادات"
    override val monthGoals = "أهداف الشهر"
    override val weekGoals = "أهداف الأسبوع"
    override val dayGoals = "أهداف اليوم"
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
    override val goalOptions = "خيارات الهدف"
    override val weekTitlePrefix = "أسبوع"
    override val thisWeekGoals = "أهداف هذا الأسبوع"
    override val openWeekDetails = "تفاصيل الأسبوع"
    override val back = "رجوع"
    override val habitsDoneOf = "من"
    override val dayScoreLabel = "إنجاز اليوم"
    override val dayNoteTitle = "ملاحظة اليوم"
    override val dayNotePlaceholder = "اكتب ملاحظاتك أو ملخص يومك هنا..."
    override val addHabitToDay = "إضافة عادة لهذا اليوم"
    override val noHabitsForDayTitle = "يومك فاضي لسه!"
    override val noHabitsForDaySubtitle = "ابدأ بإضافة أول عادة لك في أي فترة من اليوم."
    override val habitCheckedUndo = "تم إنجاز العادة"
    override val habitUncheckedUndo = "تم إلغاء الإنجاز"
    override val numberChooserTitle = "سجّل الرقم"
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
    override val reminderSectionTitle = "المنبه الحقيقي"
    override val enableAlarm = "تفعيل منبه للعادة"
    override val alarmTimeLabel = "وقت المنبه"
    override val repeatDaysLabel = "أيام التكرار"
    override val snoozeLabel = "مدة الغفوة"
    override val minutesShort = "د"
    override val soundOptionLabel = "صوت المنبه"
    override val soundSystem = "نغمة النظام"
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
    override val languageSection = "اللغة"
    override val languageArabic = "العربية"
    override val languageGerman = "Deutsch (الألمانية)"
    override val themeSection = "المظهر"
    override val themeSystem = "حسب الموبايل"
    override val themeLight = "فاتح"
    override val themeDark = "غامق"
    override val calendarSection = "التقويم والأهداف"
    override val firstDayOfWeekLabel = "أول يوم في الأسبوع"
    override val firstDayAuto = "تلقائي (السبت عربي / الإثنين ألماني)"
    override val firstDaySaturday = "السبت دائماً"
    override val firstDayMonday = "الإثنين دائماً"
    override val dayGoalsPositionLabel = "مكان أهداف اليوم"
    override val positionAboveHabits = "فوق العادات"
    override val positionBelowHabits = "تحت العادات"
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
    override val voiceHoldToRecordHint = "اضغط باستمرار للتسجيل — ارفع إيدك للحفظ"
    override val voiceHoldReleaseHint = "اضغط باستمرار للتسجيل — ارفع إيدك للحفظ"
    override val voiceRecordingReleaseNow = "جاري التسجيل... ارفع إيدك للحفظ"
    override val voiceSlideToCancel = "اسحب للجنب للإلغاء"
    override val voiceSlideUpToLock = "اسحب لفوق لقفل التسجيل"
    override val voiceLockedRecording = "جاري التسجيل (مقفول)..."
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
    override val timelineTitle = "خط اليوم"
    override val timelinePassedLabel = "عدّى من يومك"
    override val timelineRemainingLabel = "فاضل"
    override val timelineSleepLabel = "نوم"
    override val timelineAwakeLabel = "صحيان"
    override val timelineHoursShort = "س"
    override val timelineMinutesShort = "د"
    override val timelineDoneForToday = "وقت النوم"
    override val widgetTodayHabitsTitle = "عادات اليوم"
    override val widgetNoHabitsToday = "لا توجد عادات اليوم — اضغط +"
    override val widgetNoGoals = "لا توجد أهداف بعد"
    override val widgetTapToOpen = "اضغط للفتح"
    override val streakDaysUnit = "يوم"
    override val streakFreezesLeft = "تجميدات متاحة هذا الشهر"
    override val streakFrozenLabel = "الشعلة محمية بالتجميد"
    override val streakMeltingLabel = "التلج بيدوب — كمّل!"
    override val streakAtRiskLabel = "الشعلة في خطر قبل النوم!"
    override val streakEmberLabel = "جمرة جديدة — ارجع ولّعها!"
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
    override val freezeSectionTitle = "حماية السلسلة (التجميد)"
    override val freezeModeHybrid = "ذكي (موصى به)"
    override val freezeModeHybridDesc = "تجميدان مجاناً كل شهر + تكسب تجميد مع كل 3 أيام كاملة 100%."
    override val freezeModeMonthly = "حد شهري ثابت"
    override val freezeModeMonthlyDesc = "3 تجميدات تلقائية كل شهر عند الغياب."
    override val freezeModeManual = "يدوي فقط"
    override val freezeModeManualDesc = "أنت تقرر متى تستخدم التجميد بنفسك."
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
    override val guideSectionTitle = "الدليل السريع"
    override val guideOpenButton = "فتح دليل الاستخدام والأذونات"
    override val guideWelcomeTitle = "أهلاً بك في عاداتي 🔥"
    override val guideWelcomeSubtitle = "مساعدك اليومي لبناء عاداتك بهدوء ووضوح — كله على موبايلك بدون نت."
    override val guideStep1Title = "1. تقويم الشهر وأهدافك"
    override val guideStep1Body = "تابع ألوان أيامك (ممتاز / متوسط / ضعيف)، واضغط على أي أسبوع أو يوم للتفاصيل."
    override val guideStep2Title = "2. المنبه الحقيقي والميكروفون"
    override val guideStep2Body = "اضبط منبه لكل عادة بصوتك وصورتك، واضغط مطوّلاً على زر الميكروفون في الشريط السفلي لتسجيل ملاحظة صوتية فورية."
    override val guideStep3Title = "3. الشعلات والتجميد والتحليل"
    override val guideStep3Body = "الاستمرار يولّع شعلتك، والتجميد يحميك لو تعثرت، وفي صفحة التحليل تقدر تصدّر كل شيء أو تنسخ ملخص جاهز لـ ChatGPT."
    override val guideStep4Title = "4. نصيحة مهمة للمنبهات"
    override val guideStep4Body = "لأفضل موثوقية للمنبهات، راجع قسم أذونات المنبه في الإعدادات وفعّل المنبهات الدقيقة وإزالة قيد البطارية."
    override val guideStartButton = "يلا نبدأ!"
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
    override val yes = "Ja"
    override val no = "Nein"
    override val weekShort = "KW"
    override val monthPickerTitle = "Monat & Tage wählen"
    override val goodDay = "Guter Tag"
    override val mixedDay = "Gemischter Tag"
    override val badDay = "Schwacher Tag"
    override val noHabitsDay = "Keine Gewohnheiten"
    override val monthGoals = "Monatsziele"
    override val weekGoals = "Wochenziele"
    override val dayGoals = "Tagesziele"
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
    override val goalOptions = "Ziel-Optionen"
    override val weekTitlePrefix = "KW"
    override val thisWeekGoals = "Ziele dieser Woche"
    override val openWeekDetails = "Woche öffnen"
    override val back = "Zurück"
    override val habitsDoneOf = "von"
    override val dayScoreLabel = "Tagesscore"
    override val dayNoteTitle = "Tagesnotiz"
    override val dayNotePlaceholder = "Notizen oder Gedanken zum Tag..."
    override val addHabitToDay = "Gewohnheit für diesen Tag"
    override val noHabitsForDayTitle = "Noch nichts geplant!"
    override val noHabitsForDaySubtitle = "Füge deine erste Gewohnheit für einen Tagesabschnitt hinzu."
    override val habitCheckedUndo = "Als erledigt markiert"
    override val habitUncheckedUndo = "Markierung entfernt"
    override val numberChooserTitle = "Wert eingeben"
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
    override val reminderSectionTitle = "Echter Wecker"
    override val enableAlarm = "Wecker aktivieren"
    override val alarmTimeLabel = "Weckzeit"
    override val repeatDaysLabel = "Wiederholen an"
    override val snoozeLabel = "Schlummern"
    override val minutesShort = "Min"
    override val soundOptionLabel = "Weckton"
    override val soundSystem = "Systemton"
    override val soundFile = "Audiodatei"
    override val soundRecording = "Eigene Aufnahme"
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
    override val languageSection = "Sprache"
    override val languageArabic = "العربية (Arabisch)"
    override val languageGerman = "Deutsch"
    override val themeSection = "Design"
    override val themeSystem = "System"
    override val themeLight = "Hell"
    override val themeDark = "Dunkel"
    override val calendarSection = "Kalender & Ziele"
    override val firstDayOfWeekLabel = "Erster Wochentag"
    override val firstDayAuto = "Automatisch (Sa AR / Mo DE)"
    override val firstDaySaturday = "Immer Samstag"
    override val firstDayMonday = "Immer Montag"
    override val dayGoalsPositionLabel = "Position der Tagesziele"
    override val positionAboveHabits = "Über Gewohnheiten"
    override val positionBelowHabits = "Unter Gewohnheiten"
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
    override val voiceHoldToRecordHint = "Gedrückt halten — loslassen zum Speichern"
    override val voiceHoldReleaseHint = "Gedrückt halten — loslassen zum Speichern"
    override val voiceRecordingReleaseNow = "Aufnahme läuft… loslassen zum Speichern"
    override val voiceSlideToCancel = "Zum Abbrechen wischen"
    override val voiceSlideUpToLock = "Nach oben für Sperre"
    override val voiceLockedRecording = "Aufnahme gesperrt..."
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
    override val timelineTitle = "Tagesverlauf"
    override val timelinePassedLabel = "Vergangen"
    override val timelineRemainingLabel = "Übrig"
    override val timelineSleepLabel = "Schlaf"
    override val timelineAwakeLabel = "Wach"
    override val timelineHoursShort = "Std."
    override val timelineMinutesShort = "Min."
    override val timelineDoneForToday = "Schlafenszeit"
    override val widgetTodayHabitsTitle = "Heutige Gewohnheiten"
    override val widgetNoHabitsToday = "Keine Gewohnheiten heute — tippe +"
    override val widgetNoGoals = "Noch keine Ziele"
    override val widgetTapToOpen = "Zum Öffnen tippen"
    override val streakDaysUnit = "Tage"
    override val streakFreezesLeft = "Eis-Schutz diesen Monat"
    override val streakFrozenLabel = "Serie eingefroren & geschützt"
    override val streakMeltingLabel = "Das Eis schmilzt — weiter so!"
    override val streakAtRiskLabel = "Serie heute in Gefahr!"
    override val streakEmberLabel = "Neue Glut — zünde sie wieder an!"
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
    override val freezeSectionTitle = "Serien-Schutz (Eis-Freeze)"
    override val freezeModeHybrid = "Smart (Empfohlen)"
    override val freezeModeHybridDesc = "2 freie Schutz-Tage pro Monat + 1 extra je 3 perfekte Tage (100%)."
    override val freezeModeMonthly = "Monatslimit"
    override val freezeModeMonthlyDesc = "3 automatische Schutz-Tage pro Monat."
    override val freezeModeManual = "Nur manuell"
    override val freezeModeManualDesc = "Du entscheidest selbst, wann eingefroren wird."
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
    override val guideSectionTitle = "Kurzanleitung"
    override val guideOpenButton = "Anleitung & Berechtigungen öffnen"
    override val guideWelcomeTitle = "Willkommen bei Adaty 🔥"
    override val guideWelcomeSubtitle = "Dein lokaler Gewohnheits-Begleiter — 100% offline auf deinem Gerät."
    override val guideStep1Title = "1. Monatskalender & Ziele"
    override val guideStep1Body = "Sieh gute, gemischte und schwache Tage auf einen Blick und tippe auf Wochen oder Tage für Details."
    override val guideStep2Title = "2. Echte Wecker & Sprachnotizen"
    override val guideStep2Body = "Stelle echte Wecker mit eigenem Ton/Bild ein und halte den Mikrofon-Knopf unten gedrückt für schnelle Sprachnotizen."
    override val guideStep3Title = "3. Flammen, Eis-Schutz & Analyse"
    override val guideStep3Body = "Serien lassen deine Flamme wachsen, Eis schützt bei Pausen, und in der Statistik kannst du alles als ZIP oder für KI exportieren."
    override val guideStep4Title = "4. Tipp für zuverlässige Wecker"
    override val guideStep4Body = "Prüfe in den Einstellungen die Wecker-Berechtigungen (Exakte Wecker & Akku-Optimierung aus)."
    override val guideStartButton = "Los geht's!"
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

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { ArabicStrings }
