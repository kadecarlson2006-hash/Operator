# Operator away from home

At home the phone finds your computer over Wi-Fi. Anywhere else it needs a private way in, and that is what Tailscale is: an app on the
computer and on the phone that links the two, encrypted, and lets nobody else in.

**Do this after Operator works at home.** It takes about fifteen minutes. Nobody has tried it with Operator yet, so write down what
doesn't match.

You never have to paste a key or a password anywhere except in Tailscale's own sign-in.

## On the computer

1. Install Tailscale from https://tailscale.com/download and sign in. Leave it running.
2. Open https://login.tailscale.com/admin/machines , find this computer, open its "..." menu and choose **Disable key expiry**.
   Otherwise the computer is signed out after some months (180 days is usual), and Operator stops working away from home.
3. Open the **DNS** page there. Switch on **MagicDNS** if it is off, and then **HTTPS Certificates**.
   This puts your computer's name on a public list, like every secure website's. Only the name, and nobody can get in with it.
   If the name has your own name in it, rename the computer on the Machines page first.
4. In PowerShell, once: `tailscale serve --bg 8080`
   If it shows a link, open it and agree. It stays on after a restart. Never use `tailscale funnel`: that one is public.
5. Start Operator as always: `cd C:\Users\Vector\Operator; .\start-operator.ps1`
   It now prints a line like `Away from home: https://your-computer.tail1234.ts.net`.
   Open that address once in a browser on the computer, and wait until the page comes. The first time can take a minute.

## On the phone

6. Install **Tailscale** from the Play Store, sign in with the same account, and turn it on.
7. Set it to stay on: in the phone's Settings, search for **VPN**, tap the gear beside Tailscale, and turn on **Always-on VPN**.
   Leave "Block connections without VPN" off.
   In Settings, Apps, Tailscale, Battery, choose **Unrestricted**, or the phone may put it to sleep.
   Android runs one VPN at a time, so another VPN app will switch this one off.
8. In Operator: Settings, Connection. Type the name from step 5 and press Save. It should say "Connected to your computer."
   If it says "Using ... for now", it is still on the home address: wait a minute and press Save again.

## Try it

9. Turn Wi-Fi off, so that the phone is on mobile data. "Hey Operator, what time is it in Tokyo?"
10. Turn Tailscale off on the phone and ask again. The app should say "Tailscale may be off on this phone", and Operator should say so aloud. Turn it back on.

## What has to be true

- The computer is on, awake, online, and Operator is running on it. If it goes to sleep, nothing works away from home:
  Windows Settings, System, Power, and set sleep to Never while plugged in.
- The phone's own Tailscale sign-in runs out too, after some months. Then open Tailscale and sign in again.
- This works with the app as it is installed now, from your computer. There is no store version.
- It may be slower than at home, and it uses some mobile data.
- **Battery is not known yet.** Compare a day with it and a day without.

## To undo it

On the computer: `tailscale serve reset`. In Operator: clear the address box and press Save.
On the phone: turn **Always-on VPN** off in the same place as step 7.
