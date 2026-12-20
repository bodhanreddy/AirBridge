# What works where

Each system allows different things, so not every feature is on every device.

| | Android | Windows |
|---|:-:|:-:|
| Send and receive files | ✓ | ✓ |
| Drag files onto another screen | | ✓ |
| Shared clipboard (text, pictures, files) | ✓ | ✓ |
| Lead the keyboard and mouse onto other screens | | ✓ |
| Be controlled by another device | ✓ | ✓ |
| Phone as a trackpad and keyboard | ✓ | |
| Show your Android phone's notifications and calls | | ✓ |
| Talk on the computer during a call | | ¹ |
| Its own notifications on your other devices | ✓ | ¹ |
| Mirror an Android phone and control it, Pro mirroring | | ✓ |
| See and control a computer's screen | ✓ | ✓ |
| Share its screen with other devices | ✓ | ✓ |
| Its screen time on every device | ✓ | ✓ |
| Battery widgets for all your devices | | ¹ |
| AirWeb (files with any browser) | ✓ | ✓ |

¹ Windows lets only signed, packaged apps read the PC's notifications, carry call audio and show widgets. The one-file download can't do that yet: it needs a code-signing certificate. Everything else works.

The apps in this fork also work with other AirBridge apps that follow [the protocol](protocol.md), such as the ones from the
upstream project for Mac, Linux and iPhone. That is not tested here.
