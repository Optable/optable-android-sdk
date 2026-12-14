## Migrating to 2.0

This guide lists the changes to make when upgrading an app from 1.x to 2.0 of the SDK.

### Install

Change the dependency version to `v2.0.0`:

```groovy
implementation 'com.github.Optable:optable-android-sdk:v2.0.0'
```

### Profile

`profile` takes `OptableIdentifier` values instead of strings for `id` and `neighbors`, and a new `hids` parameter.
`neighbors` is a `List` instead of a `Set`.

#### Kotlin

Before:

```kotlin
optable.profile(traits, "c:12", setOf("c:id1")) { result -> /* ... */ }
```

After:

```kotlin
optable.profile(traits, OptableIdentifier.Custom("12"), listOf(OptableIdentifier.Custom("id1"))) { result -> /* ... */ }
```

#### Java

Before:

```java
optable.profile(traits, "c:12", new HashSet<>(Arrays.asList("c:id1")), result -> { /* ... */ });
```

After:

```java
optable.profile(
    traits,
    new OptableIdentifier.Custom("12"),
    Arrays.asList(new OptableIdentifier.Custom("id1")),
    result -> { /* ... */ });
```

A string you already have in `"type:value"` form can be passed as `OptableIdentifier.Raw("c:12")`. Calls that pass
only `traits` and a listener don't change.

#### Profile behavior

- `id`, `neighbors` and `hids` are encoded like `identify`, so Email addresses and phone numbers are hashed before they
  leave the device. Before 2.0 they were sent as given.
- The Google Advertising ID is added to `neighbors` and `hids` under the same rules as `targeting`, unless
  `skipAdvertisingIdDetection` is set.
- At most `OptableSDK.MAX_PROFILE_NEIGHBORS` (64) neighbors are sent, the Google Advertising ID first; the rest are
  dropped.
- An `id` that is dropped when encoded, for example an `Hem` that isn't a SHA-256 hash, makes the call fail without
  sending it, instead of attaching the traits to the device's passport.
- The request carries the same app information, user agent and ID5 signature as `targeting`, and the result is cached
  like `targeting`, so `targetingFromCache()` returns whichever of the two calls completed last.

See the [Profile API](../README.md#profile-api) section of the README for details.

### Raw identifiers

Code using `OptableIdentifier.Raw` still compiles, but the value is now checked before it is sent:

- The type before the first `:` is trimmed and lowercased.
- A known type is encoded like its typed identifier. `e:` and `p:` must already be SHA-256 hashes, like `Hem` and
  `HashedPhoneNumber`, so `Raw("e:jane@example.com")` is no longer sent. Pass a plaintext Email as
  `OptableIdentifier.Email` instead, which hashes it.
- A value with no `:`, or with an empty or whitespace-only type or value, is dropped.
- A type the SDK doesn't know is still sent as given. The DCN rejects a whole call when one of its identifiers has a
  type it doesn't recognize, so only use types your DCN supports.
