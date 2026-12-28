# SimpleLedger Native Release R8 Rules
-keep class com.beestudent.ledger.ReminderReceiver { *; }
-keep class com.beestudent.ledger.ModelsKt { *; }
-keep class com.beestudent.ledger.TransactionItem { *; }
-keep class com.beestudent.ledger.BudgetStage { *; }
-keep class com.beestudent.ledger.CustomCategory { *; }
-keep class com.beestudent.ledger.LedgerState { *; }

# Google ML Kit Chinese Text Recognition
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-keepattributes Signature, InnerClasses, EnclosingMethod
