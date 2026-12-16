# Scala 3 resolves lazy backing fields by their original name via findVarHandle.
# Removing even an unused field can break its owner's static initializer.
-keepclasseswithmembers class dicechess.**,scala.** {
    *** *$lzy*;
}
