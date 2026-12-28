# FanMenu for Android

[![Maven Central](https://img.shields.io/maven-central/v/com.alimuzaffar.lib/fanmenu?label=Maven%20Central)](https://central.sonatype.com/artifact/com.alimuzaffar.lib/fanmenu)

A menu whose buttons grow out of a corner and open like a fan, for Jetpack Compose and for XML
layouts. Put it behind a floating action button to give that a submenu, or use it on its own.

![The menu opens, is dragged, and closes](docs/demo.gif)

- As many buttons as you like, with or without icons.
- Can be moved by touch, and bounces back when it is moved too far.
- An optional background that fades in and out with the menu.
- Mirrored in right-to-left languages.
- Every button can be reached with a screen reader or a keyboard.
- Works on Android 6.0 (API 23) and later.

## Setup

Add the one that fits your app:

```kotlin
dependencies {
    // For Jetpack Compose
    implementation("com.alimuzaffar.lib:fanmenu-compose:2.0.1")

    // Or for XML layouts
    implementation("com.alimuzaffar.lib:fanmenu:2.0.1")
}
```

AppCompat, Compose and Kotlin are not part of these libraries, they are only listed as
dependencies. Gradle adds a single copy of each to your app, in the newest version that anything in
the app asks for.

## Compose

```kotlin
var expanded by rememberSaveable { mutableStateOf(false) }

FanMenu(
    items = listOf(
        FanMenuItem("Top Stories", Color(0xFFC2185B), painterResource(R.drawable.ic_top)),
        FanMenuItem("Local News", Color(0xFFE91E63), painterResource(R.drawable.ic_local)),
    ),
    expanded = expanded,
    onDismissRequest = { expanded = false },
    onItemClick = { index -> },
    modifier = Modifier.fillMaxSize(),
    background = Color.White.copy(alpha = 0.8f),
    contentPadding = PaddingValues(end = 28.dp, bottom = 28.dp),
)
```

The other parameters match the attributes below. To show a button as selected, pass its index as
`selectedIndex`.

## XML

```xml
<com.alimuzaffar.lib.widgets.FanMenuButtons
    android:id="@+id/menu"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="#CCFFFFFF"
    android:paddingEnd="28dp"
    android:paddingBottom="28dp"
    android:textColor="@android:color/white"
    android:textSize="14sp"
    android:visibility="gone"
    app:fanButtonColors="@array/button_colors"
    app:fanLeftDrawable="@array/button_icons"
    app:fanMenuLabels="@array/fan_labels" />
```

The buttons are as wide as the view, less its padding, and turn around its bottom end corner. Text
attributes such as `android:textSize` and `android:fontFamily` apply to the labels.

| Attribute | Values | Default |
| --- | --- | --- |
| `fanMenuLabels` | a `string-array`, required | |
| `fanButtonColors` | an array of colors, required | |
| `fanLeftDrawable` | an array of icons, which can have a `state_selected` | no icons |
| `fanLeftDrawablePadding` | space between the icon and the label | `8dp` |
| `fanButtonHeight` | height of the buttons | `32dp` |
| `fanAngleBetweenButtons` | degrees | `10` |
| `fanAnimationDuration` | milliseconds to grow, and again to open like a fan | `200` |
| `fanEnableTouchMovement` | whether the fan can be moved by touch | `true` |
| `fanRememberMovedPosition` | let the fan stay where it was moved to, until it is closed | `false` |
| `fanMinBounceBackAngle`, `fanMaxBounceBackAngle` | degrees upwards from where it started; beyond these it bounces back anyway | no limit |

```kotlin
menu.setOnFanButtonClickListener { index -> }
fab.setOnClickListener { menu.toggleShow() }
```

`animateIn()`, `animateOut()` and `toggleShow()` animate, `setVisibility()` opens and closes the
menu at once. `setOnFanAnimationListener` tells you when an animation starts and finishes. While the
menu is open, a tap next to the buttons closes it. While it is closed, touches go to what is below.
Without a click listener it ignores all touches.

## How it works

The buttons are drawn as shapes on a rotated canvas. Text needs more care: Android has to render
every character again for every new angle, and keeps the results. So while the fan moves, each label
is rendered once and the result is turned, using one byte per pixel, or four for emoji and shadows.
As soon as the fan stands still the text is drawn directly again, and the bitmaps are gone. In
Compose a graphics layer does the same.

## Upgrading from 1.x

- The package is `com.alimuzaffar.lib.widgets`, the Maven group `com.alimuzaffar.lib`. The class is
  still called `FanMenuButtons` and has the same attributes and listeners.
- The minimum is now API 23, it was 15. AndroidX replaces the support library.
- In right-to-left layouts the fan is mirrored. Use `paddingStart` and `paddingEnd`, and place your
  button at the `end`. `android:layoutDirection="ltr"` on the menu brings the old behavior back.
- A left padding used to make the buttons too short on the right as well, it no longer does.
- Calling `toggleShow()`, `animateIn()` or `animateOut()` during an animation turns it around, it
  used to do nothing. The animation that was interrupted does not report that it finished.
- `animateIn()` does nothing if the menu is already open.
- A tap clicks the button that is under the finger, or one very close to it. Before, only the
  direction counted, taps on the half near the corner did nothing, nor did taps longer than 200 ms.
- The fan follows the finger exactly, and can be caught while it bounces back.
- Whether the menu is open, where it was moved to and which button is selected survive rotation.
- Icons of buttons that are not selected no longer get `state_focused` after a click, and icons can
  be selected even if some buttons have none.
- Labels are centered on the button, and end with an ellipsis if they are too long.
- The `protected` fields and methods are gone.

## Building

`./gradlew :app:installDebug` installs the demo app, which shows the Compose and the XML version.

`./gradlew test` also saves the frames of each animation to `build/frames` in each module.
`./gradlew publishToMavenLocal` publishes to your machine, and
`./gradlew publishToMavenCentral` to Maven Central, which needs
[credentials and a signing key](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).

## More widgets

These share a Maven group and can be used together in one app.

- [AnimatedEditText](https://github.com/alphamu/AnimatedEditText): text fields that animate the text as you type.
- [PinEntryEditText](https://github.com/alphamu/PinEntryEditText): a field for PINs and one-time codes.
- [TickTock](https://github.com/alphamu/android-widget-ticktock): a ring that counts down or up.
- [ConnectPattern](https://github.com/alphamu/android-widget-connectpattern): dots to connect, like a lock screen pattern.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
