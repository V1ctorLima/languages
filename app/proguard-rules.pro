# Modelos lidos de JSON (lições, baralhos, progresso): mantém nomes e serializers.
-keepattributes *Annotation*, InnerClasses, Signature
-keep @kotlinx.serialization.Serializable class dev.victorlima.idiomas.** { *; }
-keepclassmembers class dev.victorlima.idiomas.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# SDK da Anthropic: usa Jackson com reflexão do Kotlin para ler e escrever o JSON da API.
-keep class com.anthropic.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keep class kotlin.Metadata { *; }
-keep class kotlin.reflect.jvm.internal.** { *; }
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, EnclosingMethod, Exceptions
-dontwarn java.beans.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn io.swagger.**
-dontwarn com.google.errorprone.**
-dontwarn io.opentelemetry.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.standardwebhooks.**
-dontwarn kotlin.reflect.jvm.internal.**
-ignorewarnings
