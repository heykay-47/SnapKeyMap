# Troubleshooting

## ADB or Shizuku refuses to grant log access

An error containing `Neither user 2000` and `GRANT_RUNTIME_PERMISSIONS` means ColorOS is blocking the shell from granting permissions.

1. Open Developer options on the phone.
2. Turn on **Disable permission monitoring**. Newer firmware may call it **Disable system optimization**.
3. If neither setting appears, switch the system language to English (United States) for a moment and reopen Developer options.
4. Read the warning before you accept. This setting relaxes manufacturer restrictions and may increase background power use.
5. Restart the phone. On ColorOS 16 the setting takes effect only after a restart. Then grant again.

ColorOS 17.0.1 may offer neither setting ([#78](https://github.com/heykay-47/SnapKeyMap/issues/78)). If the grant is still refused, use Shizuku instead of the permission:

1. Start [Shizuku](https://shizuku.rikka.app/guide/setup/).
2. In SnapKey Map, choose Shizuku as the method in setup.
3. Tap **Grant with Shizuku** and allow SnapKey Map in Shizuku. The app shows the error and says that it will use Shizuku instead.
4. Tap **Next** and finish setup.

Gestures then work only while Shizuku runs. On most phones Shizuku stops when the phone restarts.

If this doesn't work either, [report the problem](https://github.com/heykay-47/SnapKeyMap/issues/new?template=bug_report.yml) with your ColorOS version and the error text.

## The key opens an app again instead of leaving it

With **Open or leave**, check that the SnapKey Map service is on. Then switch to another app and back. In split screen, leaving closes both apps. A few apps open a screen that belongs to another app, and the key can't leave those.

## A press does nothing

Open **⋮ › Help & feedback › Press history**. If the press is listed, the entry says what ran or why nothing ran. If it isn't listed, SnapKey Map didn't notice it. Check the status on the home screen, then teach the key again.

## Nothing happens with the screen off

Press the key once with the screen off, then open **⋮ › Help & feedback › Press history**. If the press isn't listed, your phone didn't report it to SnapKey Map. Allow background activity for SnapKey Map and try again. If it is listed, the entry says what ran or why nothing ran. To choose what a gesture does then, tap it and open **With the screen off**.

## The key stops working after a restart

If the app shows **Waiting for Shizuku**, start Shizuku again. Your phone didn't grant the log permission, so the app reads the log through Shizuku.

Otherwise, open SnapKey Map and allow device-log access again. If the app shows **Paused**, tap **Connect**. You do not need to repeat the ADB grant unless you uninstalled the app or revoked the permission.

If you declined the log-access prompt, wait a minute before you try again. Check that the accessibility service is still on and that ColorOS allows background activity.

## A double press runs the single-press action

Open your phone's **Settings › Snap Key** and set Oppo's own action to None. Keep SnapKey Map open, double-press the key, and read the **Last:** text.

- `press` means the app did not recognise the double press. Update to v1.0.3 or later.
- `double press` means detection worked. Check the assigned action and that the selected app is still installed.

When you report a detection problem, include your app version, ColorOS version, assigned actions, and the text under **Last:**. Do not share an unfiltered system log. Device logs can contain sensitive information.

## Triple press says it can't be detected

Your phone's log doesn't show when you let go of the key. Start Shizuku, allow SnapKey Map in it, then teach the key again so the app can use precise input.

## No shortcuts when you long-press the app's icon

Open SnapKey Map once, then try again. If **On / off** opens the app instead, the message says what is missing.

## A Tasker task doesn't run

Turn on **Allow External Access** in Tasker › Preferences › Misc. "Sent to Tasker" means Tasker was asked to run the task. If nothing happens, check the task in Tasker. If Android no longer asks for the permission, allow it in App info › Permissions, possibly under Additional permissions.

## A press opens settings instead of switching

Start Shizuku and allow SnapKey Map in it. Turning Wi-Fi off can stop Shizuku if you started it with wireless debugging. During a call, SnapKey Map won't turn off Wi-Fi or mobile data, or turn on airplane mode.

## A press does something unexpected in one app

Look in **Settings > App rules**. **Press history**, in Help & feedback, also says when an App rule decided.

## The key doesn't do what the home screen shows

The home screen shows the actions of the active Profile. While a schedule applies, another Profile is used instead, and the home screen says which one and until when. The schedule doesn't change which Profile is active. To change it or turn it off, open **Settings > Profiles > Schedule**.

Screen-off actions, Lock-screen actions and App rules are the same in every Profile and come before it. **Press history**, in Help & feedback, says when an action came from one of them or from the scheduled Profile.

## The Profile widget doesn't switch or shows an old Profile

While a schedule applies, tapping the widget opens SnapKey Map instead of switching, because the schedule decides which Profile is used.

If Android closed SnapKey Map in the background, the widget can change about 10 minutes after a schedule starts or ends, or later. Only the widget is late: a press uses the right Profile. Open the app to update the widget. After a force stop, Android 15 and later disable the widget until you open the app.

## A broadcast does nothing

"Broadcast sent" means that Android accepted it, not that an app received it. Check that the action is the same in both apps, including capital letters, and that you chose the app. Without an app, Android usually delivers it only to apps that are already running.

## The timer doesn't start

SnapKey Map asks your clock app to run it. Check that a clock app is installed and turned on. On the lock screen, it depends on the clock app.

## A banking app refuses to open while SnapKey Map is on

Some banking apps lock you out while any accessibility service is on. They react to accessibility services in general, not to SnapKey Map in particular, and SnapKey Map can't change that. The key needs the SnapKey Map service, because key detection runs inside it.

1. Add the **SnapKey service** tile to Quick Settings. It is separate from the **Snap Key** tile, which turns only the mapping on or off.
2. Before you open the banking app, tap **SnapKey service** so it shows **Off**.
3. When you finish in the banking app, tap the tile again. With Shizuku running and SnapKey Map allowed in it, the service turns back on. Otherwise Accessibility settings opens, and you turn on **SnapKey Map** there. Your mappings stay.

On a locked phone, the tile asks you to unlock first. You can also turn **SnapKey Map** off and on in phone Settings, under **Accessibility**.

While the service is off, the app can't receive key events, take screenshots, lock the screen, use Home or Back, or tell which app is in front. If the app detects your key through logs or precise input, detection can continue until Android stops the app. Don't rely on it.

Pausing the app in **App rules** doesn't help here, because the service stays on while an app is paused.

## Why does Silent turn on Do Not Disturb?

Android lets ordinary apps reach Silent only by turning on Do Not Disturb. Shizuku lets SnapKey Map switch the ringer the way the system does, so Silent stays plain Silent and Do Not Disturb stays off. This needs Shizuku running and Android 15 or later. The one-time ADB grant only lets the app read logs, so it can't do this.

To keep Do Not Disturb off, run Shizuku and allow SnapKey Map in it.

For setup steps, see the [setup guide](setup.md).
