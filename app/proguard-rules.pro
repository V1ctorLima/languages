# Modelos lidos de JSON (lições, baralhos, progresso): mantém nomes e serializers.
-keepattributes *Annotation*, InnerClasses, Signature
-keep @kotlinx.serialization.Serializable class dev.victorlima.idiomas.** { *; }
-keepclassmembers class dev.victorlima.idiomas.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
