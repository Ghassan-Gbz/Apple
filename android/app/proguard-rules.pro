# GBZ OS release shrinking rules.
# Room, WorkManager and Compose ship their own consumer rules; keep workers by name.
-keep class com.gbz.os.productivity.reminders.ReminderWorker { *; }
-keep class com.gbz.os.productivity.FocusWorker { *; }
-keepattributes *Annotation*
