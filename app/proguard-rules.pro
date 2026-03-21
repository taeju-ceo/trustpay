# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in the SDK tools.

# Keep the charging receiver and overlay service
-keep class com.trustpay.chargingreward.ChargingReceiver { *; }
-keep class com.trustpay.chargingreward.BootReceiver { *; }
-keep class com.trustpay.chargingreward.ChargingOverlayService { *; }
