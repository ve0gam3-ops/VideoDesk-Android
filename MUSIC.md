# Video Desk Music 2.0.1 preview

Open **Music** in the Video Desk header. The existing **Music / Hi-Fi** button still opens the matching and file tools. Both sections use the same app and download history.

## Listen

- **Library** lists recent audio downloads and files you add with **＋ Files**. Select several files in Android's picker to build a library. A cloud document may still need a connection.
- Tap a title to play that recording, or use **•••** to queue it. **Play all** and **Shuffle** replace the current queue. Use **Queue → Stop & clear** to end playback. Leaving the screen lets audio continue.
- Tap the heart for a favourite. Favourites store references. Removing a favourite leaves its file alone. Online favourites need network access.
- **Info** shows the source and available technical details reported by the playback engine. Missing bitrates stay unknown.

## Find recordings

Search matches added files and selected online services. An unchecked service receives no text searches from this screen. Submitting a Spotify link requests public Spotify metadata first. The selected online services can receive the resolved title and artist. Apple IN and JP are catalogue searches. Tap the title to open the store or **Listen → Match audio on YouTube** to open Video Desk's separate YouTube matching flow, which can also check Apple listings across regions. Use **Match audio** to keep the original Spotify reference. Review alternate recordings before saving anything. The existing permission step applies to all YouTube saves.

Wikimedia Commons results play directly from upload.wikimedia.org. The menu links to the source page and licensing details. A result labelled **Close metadata** requires matching title and artist and a difference of at most two seconds. The label does not verify an identical audio recording. Use **Music / Hi-Fi** for an on-device comparison of two available files.

## Lyrics

Use **Lyrics → Find lyrics** and check the title and artist. Confirming sends those fields to LRCLIB. A close duration is required. Synced matches take priority over plain text. The player keeps lyrics and timing per media URI. Import UTF-8 LRC or text files up to 512 KiB. Tap a timed line to seek. Positive timing shifts advance the lyric display. The original export preserves the file's timing.

**Timing & translation** can add a second LRC with corresponding timestamps or a plain translation with one line per original line. Timed translations pair to the nearest line within half a second. Long-press a line to choose an installed text-processing app. That app receives the selected line. Choose **Translate** for on-device translation. Confirm the original language or use automatic detection. A language model download may be needed. A second translation replaces an existing translation only after confirmation.

## Verification

The signed preview is arm64-v8a, version code 19. The workflow checks the production signing fingerprint, required native libraries, matching regressions and a live search for Sou's ハロー. Availability probes for metadata and lyrics report separately because their results can change. Playback integration uses a separate Android 35 x86_64 debug build, a generated WAV and synthetic LRC in an emulator. The emulator does not test an upgrade on a physical ARM phone.

## Provider players

Use Music → Search, enter a title or paste a full song URL. Spotify track links open its embedded player and also allow searching by the resolved metadata. Direct Gaana and JioSaavn song links open the provider page. For a name search, select a provider or choose the preferred service. Tap play on the service page. Use Open app when the site needs sign-in, DRM support or a provider app. The provider controls playable length and region availability. Web players are separate from the background queue and cannot drive Video Desk lyric timing.

Preference remembers the selected service for this query or track only. A second tap clears it. Failed pages show a retry choice. Switching services is manual to avoid sending searches to extra sites without a choice. This routing is independently implemented. The catalogue ranks same-title, same-artist matches within two seconds ahead of unknown durations and alternate versions.
