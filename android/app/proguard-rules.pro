-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.parthsharma.clipfetch.** { *; }
-keep class com.yausername.** { *; }
-keepclassmembers class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keep class org.apache.commons.** { *; }
-keep class com.hippo.shared.** { *; }
-keepclassmembers class * implements java.io.Serializable {
    private static final long serialVersionUID;
    private java.io.ObjectStreamField[] serialPersistentFields;
    private !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
-dontwarn com.fasterxml.jackson.**
-dontwarn org.apache.commons.**
-dontwarn com.yausername.**
-dontwarn com.hippo.shared.**
