# JULI screen and background modes (0.0.23)

- Screen mode: the floating dock labeled Minimize button collapses the log and composer without pausing. Expand restores it. Move switches the compact panel between the top and bottom of the display. Pause · Use phone also minimizes the dock and releases manual touch control and Resume re-observes the screen before acting. Stop cancels the run. Confirmations remain visible even if the panel was collapsed.
- A minimized screen-mode task does not automatically bring JULI to the front on completion. The result is saved and notified when the app is not visible.
- Background mode: tap the chat composer mode chip or enter `Background: <task>`. Use Home / Recents to leave the app. The task uses only the direct read-only tools enforced by BackgroundMode, not accessibility gestures or screen captures. A user-started foreground data service keeps the process active with an ongoing notification and a Stop action. It does not restart after process death or circumvent Android permissions. A bounded wake lock helps short screen-off network requests; Android can still stop the app.
- The phone has one active interactive display. Use Pause to manually operate that display while a screen task is in progress. Background mode supports data tasks without competing for the display. Public search tools (Wikipedia, Commons, GitHub) do not need accessibility; public search queries derived from other data require explicit approval. Results include source links.

- Task Details shows the active task even if newer work is queued. Stop actions target the task that displayed them. Stopping a run also cancels its pending queue.
- If a run fails or is stopped after streaming visible text, chat saves that text under a partial-response label. After a process restart, old active checkpoints appear as interrupted. **Review request** restores the original text to an empty composer when the linked message is still present. Review the request and add any necessary attachments before sending.

## Device verification checklist
1. Start a multi-step screen task. Press minus. Verify dock collapses, progress continues, and Pause/Stop remain accessible. Use Move, rotate the device, and confirm the dock remains in reach.
2. Press Pause, open another app manually, Resume. Verify the next action uses a fresh screen observation. Confirm a sensitive action still prompts.
3. Start a background task from the chat using the mode chip (for example battery status and calendar summary). Press Home. Verify the task service notification, no screen gestures, and a saved result.
4. Start another background task and press Stop on the service notification. Confirm the task stops and the notification disappears. Check stale notification actions cannot stop a different run.
5. Repeat with notification permission denied, screen off, battery saver, and on Android 14–16. Android/OEM process termination and unavailable data permissions must not be described as a successful task.
