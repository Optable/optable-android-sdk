# Optable Android SDK [![JitPack](https://jitpack.io/v/Optable/optable-android-sdk.svg)](https://jitpack.io/#Optable/optable-android-sdk)

Kotlin SDK for integrating with an [Optable Data Connectivity Node (DCN)](https://docs.optable.co) from an Android
application.

## Contents

- [Requirements](#requirements)
- [Installing](#installing)
- [Using](#using)
    - [Identify API](#identify-api)
    - [Profile API](#profile-api)
    - [Targeting API](#targeting-api)
    - [Witness API](#witness-api)
    - [Integrating GAM](#integrating-google-ad-manager)
    - [Identify from URL](#identify-from-url)
- [Consents](#consents)
- [Demo Applications](#demo-applications)
    - [Building](#building)
- [Pull Request Titles](#pull-request-titles)

## Requirements

- Android 6.0 (API level 23) or later: the SDK's `minSdk` is 23.
- `compileSdk` 34 or later and Android Gradle Plugin 8.1.1 or later, as required by the SDK's AndroidX dependencies.
- JDK 17 or later to build your app: the SDK is compiled to Java 17 bytecode.
- Kotlin apps: Kotlin 2.0 or later, since the SDK's dependencies bring in `kotlin-stdlib` 2.1.
- The `android.permission.INTERNET` permission in your app's `AndroidManifest.xml`. The SDK doesn't declare it, so
  your app must:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

## Installing

This SDK is published using [JitPack](https://jitpack.io/), so you need to add the repository to your application build.
Add it to the `dependencyResolutionManagement` block of your `settings.gradle`:

```groovy
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url 'https://jitpack.io' }
    }
}
```

Or, in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

Projects that still declare repositories in the root `build.gradle` can add the same `maven` line to
`allprojects { repositories { ... } }` instead.

Then add the dependency to the SDK in your app `build.gradle`:

```groovy
dependencies {
    implementation 'com.github.Optable:optable-android-sdk:v2.0.0'
}
```

Or, in `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.Optable:optable-android-sdk:v2.0.0")
}
```

Replace `v2.0.0` with the latest or desired [SDK release](https://github.com/Optable/optable-android-sdk/releases).

Upgrading from 1.x? See [Migrating to 2.0](docs/migrating-to-2.0.md).

## Using

To create the instance of the `OptableSDK` you have to create `OptableConfig` with the required parameters. 
- `providedContext` Android Context (Application or Activity).
- `tenant` The tenant name associated with the configuration. E.g. `acmeco.optable.co` => `acmeco`.
- `originSlug` The DCN's Source Slug. E.g. `acmeco-sdk`.

### Creating instance

#### Kotlin

```kotlin
class TheApplication : Application() {

  companion object {
    lateinit var optable: OptableSDK
  }

  override fun onCreate() {
    super.onCreate()

    val config = OptableConfig(
      providedContext = this,
      tenant = "prebidtest",
      originSlug = "js-sdk",
    )
    optable = OptableSDK(config)
  }

}
```

#### Java

```java
public class TheApplication extends Application {

  public static OptableSDK optable;

  @Override
  public void onCreate() {
    super.onCreate();

    OptableConfig config = new OptableConfig(this, "prebidtest", "js-sdk");
    optable = new OptableSDK(config);
  }

}
```

Additionally, you can set optional parameters to `OptableConfig`:
- `host` The hostname of the Optable endpoint. Default value is "na.edge.optable.co".
- `path` The API path to be appended to the host. Default value is "v2".
- `insecure` Boolean flag that determines if insecure HTTP should be used instead of HTTPS. Default is false. Note 
that production DCNs only listen to TLS traffic. The `insecure: true` option is meant to be used by Optable 
developers running the DCN locally for testing.
- `apiKey` An optional API key for authentication. If the API Endpoint is enabled as private, a Service Account API key will be required.
- `customUserAgent` An optional custom user agent string for network requests.
- `skipAdvertisingIdDetection` Boolean flag to skip the detection of advertising IDs. Default is false. Can be
changed at any time, for example when the user grants or withdraws consent, and applies from the next call.
- `consents` Optional `OptableConsents` object for providing custom consent information. If not provided, default values will be used.
- `origin` An optional value for the HTTP `Origin` header sent with Optable API requests. Unrelated to `originSlug`.
- `cacheTtl` The time to live, in seconds, of the targeting data cached by the `targeting` and `profile` APIs. Default
value is 24 hours. See [Caching Targeting Data](#caching-targeting-data).
- `advertisingIdTimeoutMs` How long, in milliseconds, an `identify`, `targeting` or `profile` call waits for the Google
Advertising ID before it is sent without it. Default value is 100, and the minimum is 1: a smaller value waits 1 millisecond.
Expect reading the Google Advertising ID to take tens of milliseconds, depending on the device, so a much lower value
means most calls are sent without it. To never add the Google Advertising ID, use `skipAdvertisingIdDetection`.

```kotlin
val config = OptableConfig(
    providedContext = this,
    tenant = "prebidtest",
    originSlug = "js-sdk",
    host = "na.edge.optable.co",
    path = "v2",
    insecure = false,
    apiKey = API_KEY,
    customUserAgent = "",
    skipAdvertisingIdDetection = false,
    consents = OptableConsents(),
    origin = "https://www.acmeco.com",
    cacheTtl = 24 * 60 * 60L,
    advertisingIdTimeoutMs = 100L,
)
```

You can then call various SDK APIs on the instance as shown in the examples below. It's also possible to configure
multiple instances of `OptableSDK` in order to connect to other (e.g., partner) DCNs and/or reference other configured
application slug IDs.

The `identify`, `profile`, `targeting` and `witness` APIs run their network requests in the background and call your
listener on the main thread, so you can update the UI from it directly. The one exception is `tryIdentifyFromUrl()`:
when the URL has no valid `oeid`, it calls your listener immediately, on the calling thread.

By default, the SDK uses the device's default WebView user agent, obtained from `WebSettings.getDefaultUserAgent()`. The
resulting user agent string is sent to your DCN for analytics purposes. To disable this behavior, you can provide the
optional string parameter `customUserAgent`, which allows you to set whatever user agent string you would like to send
instead. For example, in Kotlin:

```kotlin
val config = OptableConfig(
  ...
  customUserAgent = "Chromium WebView",
)
```

By default, every `identify`, `targeting` and `profile` call reads the Google Advertising ID (GAID) from
`AdvertisingIdClient` in the background and adds it as a `g:` identifier (to `neighbors`, for `profile`). It is not
added to `witness` calls. The GAID is never cached, as [Google recommends](https://developer.android.com/identity/ad-id),
so if the user resets it or opts out, the next call uses the new value. A call waits up to `advertisingIdTimeoutMs` (100 milliseconds by default, 1
millisecond at least) for the GAID; if it isn't available by then, the call is sent without it. Expect reading the
GAID to take tens of milliseconds, depending on the device, so a much lower value means most calls are sent without
it. The GAID is not added when the user has opted out of ads personalization ("Limit Ad Tracking", or "Delete
advertising ID" on Android 12 and later), or when `skipAdvertisingIdDetection` is set (see below).

The SDK does not check consent before adding the GAID. If your app needs the user's consent before using the
advertising ID, set the optional boolean parameter `skipAdvertisingIdDetection` to `true` until you have it. The SDK
then never reads or sends the GAID. You can change it at any time, for example when the user grants or withdraws
consent, and the change applies from the next call. For example, in Kotlin:

```kotlin
val config = OptableConfig(
  ...
  skipAdvertisingIdDetection = true,
)

// Later, once the user has consented:
config.skipAdvertisingIdDetection = false
```

A GAID that you pass yourself with `OptableIdentifier.GoogleGaid` is always sent, regardless of
`skipAdvertisingIdDetection` or the user's ads personalization setting.

The SDK depends on `play-services-ads-identifier`, which merges the `com.google.android.gms.permission.AD_ID`
permission into your app's manifest. If your app must not declare it, remove it in your `AndroidManifest.xml`
(which needs `xmlns:tools="http://schemas.android.com/tools"` on its `<manifest>` element):

```xml
<uses-permission android:name="com.google.android.gms.permission.AD_ID" tools:node="remove" />
```

Finally, an optional string parameter `origin` can be used to set the value of the HTTP `Origin` header sent with every
Optable API request. Mobile HTTP stacks do not send an `Origin` header by
default, and your DCN uses the request origin for several server-side features: some EID resolvers require it to be
present, and it also feeds site attribution and origin validation. Set it to the origin you want your mobile traffic
attributed to, for example:

```kotlin
val config = OptableConfig(
  ...
  origin = "https://www.acmeco.com"
)
```

`origin`, and every other optional parameter, can also be set after the config has been created, which is the
convenient form from Java:

```java
OptableConfig config = new OptableConfig(this, "prebidtest", "android-sdk");
config.setOrigin("https://www.acmeco.com");
config.setApiKey(API_KEY);
config.setCacheTtl(60 * 60L);
optable = new OptableSDK(config);
```

`host`, `path`, `insecure` and `consents` are read when the `OptableSDK` instance is created, so set them before
creating it (use `setConsents()` to change consents afterwards). The other parameters apply from the next call.

### OptableIdentifier

There are many fields to identify the users. You can provide any user information using the `OptableIdentifier` class. 
Sensitive data such as email and phone number is hashed using SHA-256. 

**NOTE**: You don't need to provide all fields. Only the fields that you have are required.

> :warning: **Client-side email and phone hashing**: The SDK will compute the SHA-256 hash of the sensitive information on the client-side
> and send the hashed value to the DCN. The email address and phone number is **not** sent by the device in plain text.

Each identifier is sent to the DCN as a type-prefixed value, `prefix:value`, encoded as follows. "Normalized" means
all whitespace removed and lowercased.

| Identifier | Prefix | Encoding |
|---|---|---|
| `Email` | `e` | Normalized, then SHA-256 hashed |
| `PhoneNumber` | `p` | Normalized, then SHA-256 hashed |
| `Hem` | `e` | Normalized, not hashed. Dropped unless it is a SHA-256 hash (64 hex characters) |
| `HashedPhoneNumber` | `p` | Normalized, not hashed. Dropped unless it is a SHA-256 hash (64 hex characters) |
| `PostalCode` | `z` | Normalized |
| `IPv4` | `i4` | Whitespace removed |
| `IPv6` | `i6` | Normalized |
| `AppleIdfa` | `a` | Normalized |
| `GoogleGaid` | `g` | Normalized. Skipped if it is the same as the GAID the SDK adds automatically |
| `RokuRida` | `r` | Normalized |
| `SamsungTifa` | `s` | Normalized |
| `AmazonFireAfai` | `f` | Normalized |
| `NetId` | `n` | Whitespace removed |
| `ID5` | `id5` | Whitespace removed |
| `Utiq` | `utiq` | Normalized |
| `OptableVID` | `v` | Whitespace removed |
| `Custom(index, value)` | `c`, or `c1`..`cN` | Trimmed. `c` when `index` is null or 0 (`Custom(value)` leaves it null), otherwise `c` plus the absolute value of `index` |
| `Raw(value)` | from `value` | `value` is `type:value`, split on the first `:`. See below |

An identifier whose value is empty once encoded (for example `Email("  ")`) is dropped, not sent with an empty value or
as the hash of an empty string. So is an all-zero device ID (`AppleIdfa`, `GoogleGaid`, `RokuRida`, `SamsungTifa`,
`AmazonFireAfai`, or the GAID the SDK adds), such as `00000000-0000-0000-0000-000000000000`: it is the placeholder a
device reports when the user has opted out of ad tracking, so every opted-out device shares it. An ID with only some
zeros is sent as usual. A `Raw` with a known type follows the same rules as its typed identifier (see below).

`Email` and `PhoneNumber` always hash their value, so passing an email or phone number that is already hashed to them
hashes it a second time and it won't match. Use `Hem` and `HashedPhoneNumber` for already-hashed values instead.

`Raw` is for values that are already in `type:value` form. The type is trimmed and lowercased, so `E:` is read as `e:`. A known type is encoded exactly like its typed identifier
above: `e:` and `p:` must already be SHA-256 hashes, like `Hem` and `HashedPhoneNumber`, so a plaintext email or phone
number is dropped rather than sent; `v:` is an `OptableVID`, and `c:` or `c1:`..`cN:` a `Custom`. A type the SDK
doesn't know is sent as given. A `Raw` with no `:`, or an empty or whitespace-only type or value, is dropped. The DCN
rejects a whole `identify` or `profile` call when one of its identifiers has a type it doesn't recognize, so only use
types your DCN supports.

#### Kotlin

```kotlin
val ids = listOf(
  OptableIdentifier.Email("john.doe+test@example.com"),
  OptableIdentifier.PhoneNumber("+1(555)1234567"),
  // Already hashed? Pass it directly, it will not be hashed again:
  OptableIdentifier.Hem("da146c4d301ce4a9bf01c8384a5b2f8966b3ed853adf1ee08746be5703ebeebf"),
  OptableIdentifier.HashedPhoneNumber("e421d168fe94a7e385cf38608d8de870a5233cc6b14596dd307819b8491c4d5b"),
  OptableIdentifier.PostalCode("12345"),
  OptableIdentifier.IPv4("192.168.0.1"),
  OptableIdentifier.IPv6("2001:db8::1"),
  OptableIdentifier.AppleIdfa("a1b2c3d4-e5f6-7890-abcd-ef0123456789"),
  OptableIdentifier.GoogleGaid("38400000-8cf0-11bd-b23e-10b96e40000d"),
  OptableIdentifier.RokuRida("roku-rida-123"),
  OptableIdentifier.SamsungTifa("tifaabc"),
  OptableIdentifier.AmazonFireAfai("afaixyz"),
  OptableIdentifier.NetId("netid123"),
  OptableIdentifier.ID5("id5token"),
  OptableIdentifier.Utiq("utiqvalue"),
  OptableIdentifier.OptableVID("vidvalue"),
  OptableIdentifier.Custom("custom"),
  OptableIdentifier.Custom(1, "custom one"),
  OptableIdentifier.Raw("c2:alreadyEncoded"),
  OptableIdentifier.Raw("n:someNetId")
)
```

#### Java

```java
List<OptableIdentifier> ids = Arrays.asList(
  new OptableIdentifier.Email("john.doe+test@example.com"),
  new OptableIdentifier.PhoneNumber("+1(555)1234567"),
  // Already hashed? Pass it directly, it will not be hashed again:
  new OptableIdentifier.Hem("da146c4d301ce4a9bf01c8384a5b2f8966b3ed853adf1ee08746be5703ebeebf"),
  new OptableIdentifier.HashedPhoneNumber("e421d168fe94a7e385cf38608d8de870a5233cc6b14596dd307819b8491c4d5b"),
  new OptableIdentifier.PostalCode("12345"),
  new OptableIdentifier.IPv4("192.168.0.1"),
  new OptableIdentifier.IPv6("2001:db8::1"),
  new OptableIdentifier.AppleIdfa("a1b2c3d4-e5f6-7890-abcd-ef0123456789"),
  new OptableIdentifier.GoogleGaid("38400000-8cf0-11bd-b23e-10b96e40000d"),
  new OptableIdentifier.RokuRida("roku-rida-123"),
  new OptableIdentifier.SamsungTifa("tifaabc"),
  new OptableIdentifier.AmazonFireAfai("afaixyz"),
  new OptableIdentifier.NetId("netid123"),
  new OptableIdentifier.ID5("id5token"),
  new OptableIdentifier.Utiq("utiqvalue"),
  new OptableIdentifier.OptableVID("vidvalue"),
  new OptableIdentifier.Custom("custom"),
  new OptableIdentifier.Custom(1, "custom one"),
  new OptableIdentifier.Raw("c2:alreadyEncoded"),
  new OptableIdentifier.Raw("n:someNetId")
);
```

### Identify API

To associate a user device with an authenticated identifier such as an Email address, or with other known IDs such as
the Google Advertising ID, or even your own vendor or app level `PPID`, you can call the `identify` API as follows:

#### Kotlin

```kotlin
val ids = listOf(
  OptableIdentifier.Email("john.doe+test@example.com"),
  OptableIdentifier.PhoneNumber("+1(555)1234567")
)
optable.identify(ids) { result ->
  val msg = when (result) {
    is OptableResult.Success -> "Identify success"
    is OptableResult.Error -> "Identify error: ${result.message}"
  }
  Log.d(TAG, msg)
}
```

#### Java

```java
List<OptableIdentifier> ids = Arrays.asList(
    new OptableIdentifier.Email("john.doe+test@example.com"),
    new OptableIdentifier.PhoneNumber("+1(555)1234567")
);
optable.identify(ids, result -> {
    if (result instanceof OptableResult.Success) {
        Log.d(TAG, "Identify success");
    } else if (result instanceof OptableResult.Error<Unit> error) {
        Log.d(TAG, "Identify error: " + error.getMessage());
    }
});
```

The SDK `identify()` method will asynchronously connect to the configured DCN and send IDs for resolution. You can register an observer to
understand successful completion or errors. 

The frequency of invocation of `identify` is up to you, however for optimal identity resolution we recommended to call
the `identify()` method on your SDK instance every time you authenticate a user, as well as periodically, such as for
example once every 15 to 60 minutes while the application is being actively used and an internet connection is
available.


### Profile API

To associate key value traits with the user's device, for eventual audience assembly, you can call the profile API as
follows:

#### Kotlin

```kotlin
val traits = hashMapOf<String, Any>("gender" to "F", "age" to 38, "hasAccount" to true)
optable.profile(traits) { result ->
  when (result) {
    is OptableResult.Success<*> -> {
      Log.d(TAG, "Profile success")
    }

    is OptableResult.Error -> {
      Log.d(TAG, "Profile error: ${result.message}")
    }
  }
}
```

#### Java

```java
HashMap<String, Object> traits = new HashMap<>();
traits.put("gender", "F");
traits.put("age", 38);
traits.put("hasAccount", true);

optable.profile(traits, result -> {
    if (result instanceof OptableResult.Success) {
        Log.d(TAG, "Profile success");
    } else if (result instanceof OptableResult.Error<OptableTargeting> error) {
        Log.d(TAG, "Profile error: " + error.getMessage());
    }
});
```

The specified traits are associated with the user's device and can be used for matching during audience assembly. The
traits are of type `HashMap<String, Any>`, and should consist only of key-value pairs where the key is a string and the value is either a string, number, or
boolean.

Additionally you can provide `id` and `neighbors` to associate the profile with other identifiers, and `hids` (hint
identifiers) as in the [Targeting API](#targeting-api). They are `OptableIdentifier`s, encoded exactly as in
`identify` (see [Identify API](#identify-api)). The `id` parameter takes precedence over the passport if provided; if
it is dropped when encoded (for example an `Hem` that isn't a SHA-256 hash), the call fails without being sent rather
than attaching the traits to the passport.

#### Kotlin

```kotlin
optable.profile(
  traits,
  OptableIdentifier.Custom("12"),
  listOf(OptableIdentifier.Email("some.email@address.com"), OptableIdentifier.Custom(1, "id1")),
) { ... }
```

#### Java

```java
optable.profile(
    traits,
    new OptableIdentifier.Custom("12"),
    Arrays.asList(new OptableIdentifier.Email("some.email@address.com"), new OptableIdentifier.Custom(1, "id1")),
    result -> { ... });
```

On the DCN, `profile` works like an `identify` call followed by a `targeting` call: the `neighbors` (and the GAID) are
linked to the profile, then targeting is resolved for the `id`, or the passport when no `id` is given. The request
carries the same app information, user agent and ID5 signature as `targeting`. The DCN rejects the whole call when it
has more than 64 neighbors, so at most `OptableSDK.MAX_PROFILE_NEIGHBORS` (64) are sent, the GAID first, and trait keys
must be at most 64 characters.

On success, `result.data` is an `OptableTargeting` parsed from the `profile` response, with the same fields as the
[Targeting API](#targeting-api) result. Like `targeting`, `profile` caches it, so `targetingFromCache()` returns the
result of whichever of the two calls completed last.

### Targeting API

To get the targeting key values associated by the configured DCN with the device in real-time, you can call the
`targeting` API as follows:

#### Kotlin

```kotlin
val ids = listOf(
  OptableIdentifier.Email("test@test.com"),
)
optable.targeting(ids) { result ->
    val requestBuilder = AdManagerAdRequest.Builder()

    when (result) {
        is OptableResult.Success<OptableTargeting> -> {
            val audiences = result.data.gamTargetingKeywords
            // Apply
        }

        is OptableResult.Error<OptableTargeting> -> {
            Log.d(TAG, "Targeting error: ${result.message}")
        }
    }
}
```

#### Java

```java
List<OptableIdentifier> ids = Arrays.asList(
        new OptableIdentifier.Email("test@test.com")
);
optable.targeting(ids, result -> {
    if (result instanceof OptableResult.Success<OptableTargeting> success) {
        Map<String, List<String>> audiences = success.getData().getGamTargetingKeywords();
        // Apply
    } else if (result instanceof OptableResult.Error<OptableTargeting> error) {
        Log.d(TAG, "Targeting error: " + error.getMessage());
    }
});
```

On success, `result.data` is an `OptableTargeting` with the following fields:

- `gamTargetingKeywords` A `Map<String, List<String>>` of key values for Google Ad Manager: for each audience in the
response that has a `keyspace`, the keyspace mapped to the audience IDs. Apply them with
`AdManagerAdRequest.Builder.addCustomTargeting()`, see [Integrating GAM](#integrating-google-ad-manager).
- `openRtbJson` The response's `ortb2` object as a JSON string, to merge into an OpenRTB bid request, for example with
Prebid SDK's `TargetingParams.setGlobalOrtbConfig()`. `null` if the response has none.
- `targetingData` The complete response as an `org.json.JSONObject`, for reading any other fields.

The resulting key values are typically sent as part of a subsequent ad call. Therefore we recommend that you
either call `targeting()` before each ad call, or in parallel periodically, caching the resulting key values which you
then provide in ad calls.

#### Resolver hints (ID5 Mobile In-App)

Some third-party identity resolvers, such as [ID5](https://id5.io/) Mobile In-App, require additional context to return
an identifier. The SDK automatically attaches the following parameters to every `targeting` call:

- `bundle` — the app's package name.
- `ver` — the app's version name.
- `ua` — the device user agent (the same value sent in the `User-Agent` header; overridable via `customUserAgent`).

You can supply additional hint identifiers (HIDs) through an overload of `targeting()` that accepts a `hids` list. Each
hint is encoded exactly like the primary identifiers — with its Optable type prefix (for example `e:`, `p:`, `g:`,
`i6:`, and custom `c1:`…`c9:` used for a publisher-provided user ID), and, as with the primary `ids` list, the
device's Google Advertising ID is added automatically when available. Any identifier type may be passed as a hint -
the SDK forwards hints as-is, and which of them a resolver consumes is determined server-side.

The ID5 signature is managed by the SDK: when a `targeting` or `profile` response returns one, it is cached on the device and
resent automatically on subsequent `targeting` and `profile` calls to increase ID5 resolve rates and accuracy. No application code is required.

##### Kotlin

```kotlin
val ids = listOf(OptableIdentifier.Email("test@test.com"))
val hids = listOf(
    OptableIdentifier.IPv6("2001:0db8:5b96:0000:0000:426f:8e17:642a"),
    OptableIdentifier.PhoneNumber("+1(555)1234567"),
    OptableIdentifier.Email("user@example.com"),
    OptableIdentifier.Custom(1, "puid-value"),
)
optable.targeting(ids, hids) { result ->
    when (result) {
        is OptableResult.Success<OptableTargeting> -> {
            // Targeting key-values are available via result.data.
        }

        is OptableResult.Error<OptableTargeting> -> {
            Log.d(TAG, "Targeting error: ${result.message}")
        }
    }
}
```

##### Java

```java
List<OptableIdentifier> hids = Arrays.asList(
        new OptableIdentifier.IPv6("2001:0db8:5b96:0000:0000:426f:8e17:642a"),
        new OptableIdentifier.PhoneNumber("+1(555)1234567"),
        new OptableIdentifier.Email("user@example.com"),
        new OptableIdentifier.Custom(1, "puid-value")
);
optable.targeting(ids, hids, result -> {
    if (result instanceof OptableResult.Success<OptableTargeting> success) {
        // success.getData() exposes the targeting key-values.
    } else if (result instanceof OptableResult.Error<OptableTargeting> error) {
        Log.d(TAG, "Targeting error: " + error.getMessage());
    }
});
```

#### Caching Targeting Data

The `targeting` and `profile` APIs automatically cache the resulting key value data in client storage on success. You can subsequently
retrieve the cached key value data as follows:

##### Kotlin

```kotlin
val targeting = optable.targetingFromCache()
if (targeting != null) {
    // Apply
}
```

##### Java

```java
OptableTargeting optableTargeting = optable.targetingFromCache();
if (optableTargeting != null) {
    // Apply
}
```

You can also clear the locally cached targeting data:

```kotlin
optable.targetingClearCache()
```

Note that both `targetingFromCache()` and `targetingClearCache()` are synchronous.

##### Cache expiry

The cached targeting data has a time to live of 24 hours by default. Once the cached data is older than the TTL,
`targetingFromCache()` treats it as absent: it returns `null` and clears the expired data from storage. Call
`targeting()` again to refresh it.

You can change the TTL with the `cacheTtl` parameter of `OptableConfig`, which is expressed in
seconds. For example, to expire the cached targeting data after one hour:

```kotlin
val config = OptableConfig(
  ...
  cacheTtl = 60 * 60L,
)
```

Setting `cacheTtl` to zero or less effectively disables the cache, since the data is then considered
expired as soon as it is stored.

### Witness API

To send real-time event data from the user's device to the DCN for eventual audience assembly, you can call the witness
API as follows:

#### Kotlin

```kotlin
optable.witness(
  "GAMBannerFragment.loadAdButtonClicked",
  hashMapOf("exampleKey" to "exampleValue", "anotherExample" to 123, "foo" to false)
) { result ->
  when (result) {
    is OptableResult.Success<*> -> {
      Log.d(TAG, "Witness success")
    }

    is OptableResult.Error -> {
      Log.d(TAG, "Witness error: ${result.message}")
    }
  }
}
```

#### Java

```java
HashMap<String, Object> eventProperties = new HashMap<>();
eventProperties.put("exampleKey", "exampleValue");
eventProperties.put("exampleKey2", 123);
eventProperties.put("exampleKey3", false);

optable.witness("GAMBannerFragment.loadAdButtonClicked", eventProperties, result -> {
    if (result instanceof OptableResult.Success) {
        Log.d(TAG, "Witness success");
    } else if (result instanceof OptableResult.Error<Unit> error) {
        Log.d(TAG, "Witness error: " + error.getMessage());
    }
});
```

The specified event type and properties are associated with the logged event and which can be used for matching during
audience assembly. The optional witness event properties are of type `HashMap<String, Any>`, and should consist only of key-value pairs where the key is
a string and the value is either a string, number, or boolean.

### Integrating Google Ad Manager

We can further extend the above `targeting` example to show an integration with
a [Google Ad Manager](https://admanager.google.com/home/) ad server account:

#### Kotlin

```kotlin
private lateinit var optable: OptableSDK

private fun onClickLoadAd() {
  val ids = listOf(OptableIdentifier.Email("test@test.com"))
  optable.targeting(ids) { result ->
    val requestBuilder = AdManagerAdRequest.Builder()

    when (result) {
      is OptableResult.Success<OptableTargeting> -> {
        applyOptableToGam(requestBuilder, result.data)
      }

      is OptableResult.Error<OptableTargeting> -> {
        Log.d(TAG, "Targeting error: ${result.message}")
      }
    }

    adView.loadAd(requestBuilder.build())
  }
}

private fun applyOptableToGam(builder: AdManagerAdRequest.Builder, targeting: OptableTargeting?) {
  if (targeting == null) return

  for (entry in targeting.gamTargetingKeywords.entries) {
    builder.addCustomTargeting(entry.key, entry.value)
  }
}
```

#### Java

```java
    private AdManagerAdView mAdView;

    private void onClickLoadAd() {
      List<OptableIdentifier> ids = Arrays.asList(new OptableIdentifier.Email("test@test.com"));
      optable.targeting(ids, result -> {
        AdManagerAdRequest.Builder requestBuilder = new AdManagerAdRequest.Builder();
    
        if (result instanceof OptableResult.Success<OptableTargeting> success) {
          applyOptableToGam(requestBuilder, success.getData());
        } else if (result instanceof OptableResult.Error<OptableTargeting> error) {
          Log.d(TAG, "Targeting error: " + error.getMessage());
        }
        mAdView.loadAd(requestBuilder.build());
      });
    }

    private void applyOptableToGam(AdManagerAdRequest.Builder builder, @Nullable OptableTargeting targeting) {
      if (targeting == null) return;
    
      for (Map.Entry<String, List<String>> entry : targeting.getGamTargetingKeywords().entrySet()) {
        builder.addCustomTargeting(entry.getKey(), entry.getValue());
      }
    }
```

Working examples are available in the Kotlin and Java SDK demo applications.

## Identify from URL

You can identify visitors arriving from Email newsletters. If you send Email newsletters that contain links to your application (e.g., deep links), then you may want to
automatically _identify_ visitors that have clicked on any such links via their Email address.

### Insert oeid into your Email newsletter template

To enable automatic identification of visitors originating from your Email newsletter, you first need to include an *
*oeid** parameter in the query string of all links to your website in your Email newsletter template. The value of the *
*oeid** parameter should be set to the SHA256 hash of the lowercased Email address of the recipient. For example, if you
are using [Braze](https://www.braze.com/) to send your newsletters, you can easily encode the SHA256 hash value of the
recipient's Email address by setting the **oeid** parameter in the query string of any links to your application as
follows:

```
oeid={{${email_address} | downcase | sha2}}
```

The above example uses various personalization tags as documented
in [Braze's user guide](https://www.braze.com/docs/user_guide/personalization_and_dynamic_content/) to dynamically
insert the required data into an **oeid** parameter, all of which should make up a _part_ of the destination URL in your
template.

### Capture clicks on deep links in your application

In order for your application to open on devices where it is installed when a link to your domain is clicked, you need
to [configure and prepare your application to handle deep links](https://developer.android.com/training/app-links/deep-linking)
first.

When Android launches your app after a user clicks on a link, it will start your app activity with your configured
_intent filters_. You can then obtain the `Uri` of the link by calling `getData()`, and pass it to the SDK's
`tryIdentifyFromUrl()` API which will automatically look for `oeid` in the query parameters of the `String` and call
`identify` with its value if found.

#### Kotlin

```kotlin
optable.tryIdentifyFromUrl(url) { result ->
  val msg = when (result) {
    is OptableResult.Success -> "Identify success"
    is OptableResult.Error -> "Identify error: ${result.message}"
  }
  Log.d(TAG, msg)
}
```

#### Java

```java
optable.tryIdentifyFromUrl(url, result -> {
    if (result instanceof OptableResult.Success) {
        Log.d(TAG, "Identify success");
    } else if (result instanceof OptableResult.Error<Unit> error) {
        Log.d(TAG, "Identify error: " + error.getMessage());
    }
});
```

## Consents

The SDK supports GDPR, IAB TCF, IAB GPP. You can set the most common consent values like this:
```kotlin
val consents = OptableConsents(
  gdprSubject = true,               // User is in scope of GDPR
  gdprConsent = "consent-string",   // IAB TCF consent string
  gpp = "gpp-string",               // IAB GPP string
  gppSid = "1,2",                   // GPP section IDs (comma-separated)
  reg = "gdpr",                     // Regulatory framework to apply (e.g., "gdpr")
)

optable.setConsents(consents)
```

Parameters: 
- `gdprSubject` A boolean indicating whether GDPR applies. This value should be present when gdpr_consent is supplied.
If not set, SDK will try to fetch data from SharedPreferences (key `IABTCF_gdprApplies`), as stated in
[standard](https://github.com/InteractiveAdvertisingBureau/GDPR-Transparency-and-Consent-Framework/blob/master/TCFv2/IAB%20Tech%20Lab%20-%20CMP%20API%20v2.md#in-app-details)
- `gdprConsent` TCF EU v2 consent string. If not set, SDK will try to fetch data from SharedPreferences (key `IABTCF_TCString`), as stated in
[standard](https://github.com/InteractiveAdvertisingBureau/GDPR-Transparency-and-Consent-Framework/blob/master/TCFv2/IAB%20Tech%20Lab%20-%20CMP%20API%20v2.md#in-app-details).
- `gpp`  GPP privacy string.
If not set, SDK will try to fetch data from SharedPreferences (key `IABGPP_HDR_GppString`), as stated in
[standard](https://github.com/InteractiveAdvertisingBureau/Global-Privacy-Platform/blob/main/Core/CMP%20API%20Specification.md)
- `gppSid`  A comma-separated list of up to two sections applicable in a given GPP privacy string. This value is required when gpp is present.
If not set and `gpp` is read from SharedPreferences key `IABGPP_HDR_GppString`, SDK will also read key `IABGPP_GppSID`, as stated in
[standard](https://github.com/InteractiveAdvertisingBureau/Global-Privacy-Platform/blob/main/Core/CMP%20API%20Specification.md)
- `reg` Optable privacy regulation override, which can be one of: `gdpr`, `can`, `us`, or `null` and will override all other privacy regulations when present.

You can also pass the consents when creating the SDK, with the `consents` parameter of `OptableConfig`. A
later call to `setConsents()` replaces them as a whole: a value not set in the new `OptableConsents` is no longer sent,
unless it is found in SharedPreferences.

**NOTE**: The custom values provided to `OptableConfig` or `setConsents()` take precedence over the values found in
SharedPreferences.

## Demo Applications

The Kotlin and Java demo applications show a working example of the APIs, as well as
an integration with the [Google Ad Manager](https://admanager.google.com/home/) ad server, enabling the targeting of
ads served by GAM to audiences activated in the [Optable](https://optable.co/) DCN.

The demo applications connect to an [Optable](https://optable.co/) demo DCN, tenant `prebidtest`, with the source
slug `android-sdk`. They also show an integration with the
[Prebid Mobile SDK](https://docs.prebid.org/prebid-mobile/pbm-api/android/code-integration-android.html). The demo apps
depend on the [GAM Mobile Ads SDK for Android](https://developers.google.com/ad-manager/mobile-ads-sdk/android/quick-start)
and load ads from a GAM account operated by [Optable](https://optable.co/).

### Building

To build the Kotlin demo app, from [Android Studio](https://developer.android.com/studio), navigate to `File > Open` and
open the `DemoApp/DemoAppKotlin` directory. To build the Java demo app, open the `DemoApp/DemoAppJava` directory. In
both cases, you should be able to build and run the resulting project directly. By default, the demo apps build the SDK
from the source in this repository (`useReleaseSdk=false` in the demo's `gradle.properties`). Set `useReleaseSdk=true` to
use a published release from [JitPack](https://jitpack.io/) instead.

### Development

Test coverage is measured using the Kotlinx Kover plugin. To generate a report, run the following command:

```bash
./gradlew android_sdk:koverHtmlReportDebug
```

The HTML report will be available at `./android_sdk/build/reports/kover/htmlDebug/index.html`.

## Pull Request Titles

PR titles follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) with an optional scope, and a `!` after the type or scope for a breaking change:

```
type(scope): summary
```

Examples:

```
fix: drop empty and all-zero identifiers
feat: allow setting the HTTP Origin header
ci: add a tag release workflow that bumps and pushes the release tag
feat!: restrict Custom identifiers to c / cN and add OptableVID
```

Types, closed list: `feat`, `fix`, `perf`, `refactor`, `test`, `docs`, `ci`, `chore`.

- Start the summary lowercase, in the imperative mood (`add`, not `adds` or `added`), with no trailing period.
- Keep the whole title under 72 characters.
- The scope is optional. Add it when it helps place the change, in one short lowercase word.
- For a breaking change, add the `!` and tick "Breaking change" in the PR description.
- Dependabot PRs keep the title Dependabot gives them.
