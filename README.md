# Escape Keyboard

[Українською](README.uk.md)

A full PC-style keyboard for Android: Esc, Ctrl, Alt, Tab, Fn, arrow keys,
Home/End/Del and F1–F12, with real modifier chording. Made for SSH clients,
terminals, remote desktops and anyone who misses a desktop layout on a phone.

Escape Keyboard is a reworked fork of [Hacker's Keyboard](https://github.com/klausw/hackerskeyboard)
by Klaus Weidner, including later changes by Maxim Pulya, rebuilt for Android 17.

**[Download the latest APK](../../releases/latest)**

- Package: `app.escapekeyboard`
- Android 5.0 or newer, targets Android 17 (API 37)
- Permissions: vibration and the user dictionary only. No internet access:
  nothing you type can leave the device.

| | Light | Dark |
|---|---|---|
| **Google** | ![Google light](docs/screenshots/keyboard-google-light.png) | ![Google dark](docs/screenshots/keyboard-google-dark.png) |
| **Cupertino** | ![Cupertino light](docs/screenshots/keyboard-cupertino-light.png) | ![Cupertino dark](docs/screenshots/keyboard-cupertino-dark.png) |
| **Keycap** | ![Keycap light](docs/screenshots/keyboard-keycap-light.png) | ![Keycap dark](docs/screenshots/keyboard-keycap-dark.png) |

## Features

**Layouts and languages**
- Compact 5-row, full 5-row and 4-row layouts.
- For narrow phones, optional: Ukrainian and Russian with 11 keys in a row in portrait
  (three rows of 11 letters); the compact layout's extra row as navigation keys (Esc, Del,
  Tab, Home, End, arrows), with emoji, clipboard, voice and next-language keys in place of
  the bottom row's arrows.
- Optional: English in the 4-row layout on the same 11-column grid (` before 1, \\ after P,
  ; and ' after L, - and / after M), and the keyboard raised up to 6 mm above the bottom edge
  (a case's rim, the system swipe from the bottom).
- Ukrainian and Russian ЙЦУКЕН in the compact layout, about 30 languages in
  compact form and 40+ overall; ₴ on the long press of $ and 4.
- English in Dvorak, Colemak, Colemak-DH, Workman, QWERTZ and AZERTY (with the English
  dictionary): turn them on in Input languages.
- Optionally remembers the input language for each app.
- One extra key can be emoji, the clipboard, a globe (next language) or voice input: Tab left
  of the space bar in Compact, the gear in the other layouts (Settings stay on a long press).
  A long press on that key, or on Tab left of the space bar, offers all the others and
  Android's keyboard picker.

**Terminal**
- A custom key row above the keyboard with macros (off by default).
- Ctrl and Alt work as real modifiers and light up while active.
- Text selection like on a PC: tap Shift, then arrows, Home/End or PgUp/PgDn (or swipe
  along the space bar in cursor mode); add Ctrl for whole words. Ctrl+A selects all.

**Typing**
- Built-in dictionaries for Ukrainian, Russian and English: suggestions and
  autocorrection. It fixes a neighbouring key, a missed, extra or doubled letter and two
  swapped letters, and weighs the words by the one before.
- Optional, off by default: web addresses, emails and paths (github.com, me@mail.ua,
  ~/src) are left as typed instead of being split and autocorrected, and a long press on
  "." in address fields offers .com, .ua, .net, .org and more.
- Clipboard history in a floating window: pin, edit, swipe to delete with undo. Long-press
  Enter to open it; it closes after a paste.
- Two tabs in it: General, where every copy goes, and Important, for passwords and other
  texts you keep apart so they aren't pasted by mistake (up to 50, never removed by the size
  or age settings). Hold an entry to move it there and back.
- Emoji panel and voice input through the voice keyboard or speech recognition app you pick
  (Automatic by default: the first installed voice keyboard).
- Gesture typing, off by default: slide a finger across the letters and lift to get the word,
  with other guesses in the suggestion strip. Built-in Ukrainian, Russian and English word
  lists; the trail is a smooth stroke in the theme's accent colour.
- Inline autofill suggestions from your password manager (Android 11+).
- Also optional and off by default:
  - Shift taps change the case of selected text: UPPER, lower, Capitalised.
  - The emoji panel closes after an emoji is picked.
  - Text copied less than a minute ago is offered first in the suggestion strip, never for
    passwords, in incognito or on the lock screen.
  - Persian: a long press on space offers the zero-width non-joiner (ZWNJ).
  - Keys vibrate in Do Not Disturb too.

**Gestures**
- Swipe along the space bar to switch the language or to move the cursor (then switch the
  language with the extra key set to the globe).
- Slide from ?123 (off by default): it switches as soon as it's pressed; slide to a symbol
  and let go to type it and return to the letters.
- Swipe left from Backspace (off by default) selects characters or words to delete: lift
  the finger to delete them, slide back to cancel. Not in terminals, where Backspace works
  as before.
- One-handed mode: keys move to the left or right edge, 60–95% wide. Drag the
  handle in the empty side to change the width. It can also be bound to a swipe left
  or right, or turned on and off from a key in the long-press popup of the comma or of
  the extra key that replaces the gear (off by default). Portrait only unless "In landscape too" is on; in landscape the keys
  are as wide as in portrait.

**Themes**
- Google (optionally in the wallpaper's colours, Material You), Cupertino, Keycap, Mechanical,
  Retro Terminal and Material in light and dark; Real Keycaps (cut from a photo of a real
  keyboard), Graphite and the classic Hacker's Keyboard themes.
- A theme picker with a preview of each theme. For the themes that have both, choose per theme:
  Auto (follows the system), light or dark, on the card of the theme in use.
- Optionally, the keys take the colours of [omalauncher](https://github.com/SimonSchubert/omalauncher)'s
  Omarchy theme (its live wallpaper "Omarchy"), changing with it.
- Theme and look: the gaps between the keys (any theme) and the height of the small symbols
  on the keys, with a preview of the keyboard that stays at the top while the settings scroll.

<img src="docs/screenshots/theme-picker.png" alt="Theme picker" width="360">

**Settings**
- Material 3 settings with full Ukrainian and Russian translations, grouped by what they change
  (rows and size, theme, terminal keys, typing, gestures, correction, privacy, clipboard), with a
  live keyboard preview on the rows and theme screens.
- An optional notification (off by default) that brings the keyboard up in the open app.

## Installing

1. Download `EscapeKeyboard-*.apk` from [Releases](../../releases) and install it.
2. Open Escape Keyboard and follow the two steps on the start screen:
   turn it on in the system input settings, then make it the active keyboard.

It installs as a separate app next to Hacker's Keyboard. Settings are not
carried over.

## Custom key row and macros

Settings → Terminal and PC keys → Custom key row. Keys are separated by spaces:

| Entry | Example |
|---|---|
| Key names | `Esc Tab Enter Bksp Del Ins Home End PgUp PgDn Up Down Left Right F1`…`F12` |
| Modifiers | `Ctrl Alt`, which toggle like the keys on the keyboard |
| Combinations | `Ctrl+C Alt+F Ctrl+Left` |
| Any single character | `\| ~ / -` |
| Text in quotes, typed as is | `"sudo "` `"\| grep "` `"\n"` for a new line |
| Editing | `Copy Cut Paste PastePlain SelectAll SelectWord Undo Redo` (`PastePlain` pastes the text alone, without links or formatting), `DelWord` deletes the word before the cursor (like Ctrl+Backspace) |
| Panels | `Clipboard Emoji Voice`, `OneHand` turns one-handed mode on and off |
| Date and time | `Date Time DateTime`; a format after a colon: `Date:dd.MM.yyyy` `Time:HH:mm:ss` `DateTime:"d MMM HH:mm"` |
| Media | `Play Next Prev VolUp VolDown Mute` |

The default row is `Esc Tab Ctrl Alt | ~ / - "sudo " "| grep "`.

- Arrows and Backspace repeat while held.
- A long row scrolls, and scrolling never types anything.
- Names are not case sensitive: `copy` works as well as `Copy`.
- The names in the last four rows of the table are new in this release and now run
  commands. If your row had such a word without quotes (`Date`, `Next`, `Mute`…) and it
  should still type the word, put it in quotes: `"Date"`.
- Terminals ignore Copy, Cut and Paste as commands: there Paste types the clipboard,
  and Copy never becomes Ctrl+C. SelectAll, Undo and Redo send nothing to a terminal,
  where Ctrl+A and Ctrl+Z mean something else.
- The date format is Java's `SimpleDateFormat`; without one, or with a wrong one,
  it is `yyyy-MM-dd`, `HH:mm` and `yyyy-MM-dd HH:mm`.

## Building

Requirements: JDK 21, Android SDK (platform 37, build-tools 37.0.0),
NDK 29.0.14206865, CMake 4.1.2.

```bash
./gradlew assembleRelease   # APK, for installing by hand
./gradlew bundleRelease     # AAB, for Google Play
```

Release builds are signed with the key described in `keystore.properties`
(next to `settings.gradle`, never committed):

```properties
storeFile=escape-keyboard-upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

Without that file, release builds fall back to the local debug key. That is
fine for side-loading but cannot update an official build and is rejected by
Google Play.

The built-in dictionaries are generated by [tools/dict](tools/dict/README.md).

## Privacy

See [PRIVACY.md](PRIVACY.md). In short:
- the keyboard has no internet permission;
- clipboard history stays on the device and is excluded from backups, is hidden on the lock
  screen, and unpinned entries can expire after an hour, a day, 7 or 30 days;
- in private fields (incognito tabs) it learns nothing; "Always incognito" turns learning off
  everywhere, and learned words can be cleared in one tap;
- texts from password managers are not saved;
- the offer of freshly copied text in the suggestion strip is off by default and never
  shows in password fields, incognito or on the lock screen.

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).

This product is a modified version of Hacker's Keyboard, which is based on the
Android Open Source Project keyboard. [NOTICE](NOTICE) lists the retained
copyright notices and third-party components.

The dictionaries are built from [wordfreq](https://github.com/rspeer/wordfreq)
data by Robyn Speer, licensed under CC BY-SA 4.0, with word pairs and words counted in the
[Leipzig Corpora Collection](https://wortschatz.uni-leipzig.de) (CC BY) and
[Tatoeba](https://tatoeba.org) (CC BY 2.0 FR).
