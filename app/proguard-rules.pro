# Gson doc du lieu qua reflection theo ten field, nen R8 doi ten field model se lam JSON parse ra null
# AGP 9 bat android.r8.strictFullModeForKeepRules: -keep class khong con ngam giu
# constructor mac dinh, nen khai bao <init> ro rang cho Gson.
-keep class com.foodgo_app.model.** { <fields>; <init>(...); }

# ApiService duoc Retrofit goi qua dynamic proxy, khong co call site tinh de R8 nhin thay
-keep,allowobfuscation,allowshrinking interface com.foodgo_app.api.ApiService

# Giu generic signature cua field model cho Gson. KHONG du cho lop an danh new TypeToken<...>() {}:
# dung TypeToken.getParameterized(...) (xem CartRepository)
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
