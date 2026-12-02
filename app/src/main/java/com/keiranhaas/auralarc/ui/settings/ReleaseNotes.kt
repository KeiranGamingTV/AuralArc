package com.keiranhaas.auralarc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle

data class ReleaseNoteEntry(
    val version: String,
    val notes: List<String>
)

object ReleaseNotes {

    val entries: List<ReleaseNoteEntry> =
        listOf(
            ReleaseNoteEntry(
                version = "1.5.2",
                notes = listOf(
                    "Added a notice about the Keep Android Open campaign, which opposes Google's planned developer verification for all Android apps. It appears each time you open AuralArc until January 2027. Tap Learn More to read about it, or Dismiss to continue."
                )
            ),
            ReleaseNoteEntry(
                version = "1.5.1",
                notes = listOf(
                    "Playlists: tap the new pencil button to edit a playlist. Rename it, change its artwork, add songs, remove several songs at once, and drag songs into a new order, then Save.",
                    "Your library now appears right away when you reopen the app, showing how it looked last time while it refreshes.",
                    "Music folders on SD cards and USB drives are now remembered properly after you restart the app.",
                    "Fixed Audio Analysis showing wrong values such as NaN or impossible dBFS levels on some files.",
                    "Three-dot menus: added Go to Album and Go to Artist, and the Queue menu now includes Track Info.",
                    "Removed the All files access permission. To find .lrc and .dlrc lyric files, add the folder they're in using the Folder Picker. The Find Lyrics Automatically setting has been removed."
                )
            ),
            ReleaseNoteEntry(
                version = "1.5",
                notes = listOf(
                    "Introduced color themes: choose Purple, Ocean, Forest, Sunset, or Rose in Settings > Appearance. Power Saving Mode still uses its own black look.",
                    "Redesigned the first-time setup process. It now walks you through media access, notifications, music folders, lyrics, your look, and Navidrome, then builds your library with live progress.",
                    "Added Run Setup Again in Settings to revisit the optional setup steps any time.",
                    "Added an Enable Navidrome switch in Settings. If you don't use Navidrome, you can hide it completely.",
                    "Added a Sleep Timer with presets and a custom time, found in the Now Playing menu.",
                    "Added Playback Speed from 0.5x to 2.0x with the pitch kept natural. Your speed is remembered.",
                    "Introduced Audio Analysis to Track Info: loudness, true peak, dynamic range, clipping, silence, stereo balance, frequency balance, and suggested gain, with an explanation for every value.",
                    "Added an Audio Info view that shows each stage your song goes through on its way to your speakers.",
                    "Track Info now shows more tags and has collapsible sections.",
                    "Now Playing: bigger album art, smaller title, artist, and badges, and the lyrics preview now sits just below the screen until you scroll.",
                    "The seekbar now moves smoothly instead of in steps, and the start of the bar no longer looks empty.",
                    "Lyrics and DLRC badges now appear before the HD badge.",
                    "Updated AuralArc to target Android 15 and moved to the latest build tools."
                )
            ),
            ReleaseNoteEntry(
                version = "1.4.3",
                notes = listOf(
                    "Today's Picks now works with both your Local library and Navidrome, using whichever one you're currently listening to.",
                    "Today's Picks now favors the genre you've been playing most lately, with a few songs from other genres mixed in for variety.",
                    "Added a \"Lyrics\" badge next to songs that have lyrics, and a \"DLRC\" badge next to songs that have a Duet LRC file.",
                    "Added an optional \"Find Lyrics Automatically\" setting that finds .lrc and .dlrc files next to your songs without using the Folder Picker. The Folder Picker still works.",
                    "Reduced the thickness of the outline on dark-colored Duet LRC lyrics.",
                    "Metadata editing now works for every supported format. You can edit title, artist, album, album artist, genre, year, track and disc on WAV, AIFF, Opus and AAC files, and on ALAC and 3GP files.",
                    "Fixed WAV files silently ignoring edits, such as genre and year.",
                    "Cover art can now be added to albums that include WAV, AIFF, Opus and AAC songs.",
                    "WAV, AIFF, Opus, AAC and WMA tags are now read from the file, so your edits show up after a library rescan.",
                    "AMR files can't be edited because the format has no tag fields, and AuralArc now tells you that."
                )
            ),
            ReleaseNoteEntry(
                version = "1.4.2",
                notes = listOf(
                    "Added Send Feedback to About, which opens a GitHub issue with your app and device info filled in.",
                    "Added Share Crash Log to About, so you can send the details if the app ever crashes.",
                    "Added Check for Updates to About, which looks for a newer release on GitHub when you tap it."
                )
            ),
            ReleaseNoteEntry(
                version = "1.4.1",
                notes = listOf(
                    "Fixed song titles no longer being bold in the library.",
                    "Widgets: album art is now sharper, especially on the Medium and Large widgets.",
                    "Widgets: on the taller layouts, the album art now grows to fill the available space."
                )
            ),
            ReleaseNoteEntry(
                version = "1.4",
                notes = listOf(
                    "Added an Equalizer screen with presets.",
                    "Added Sound Effects: Bass Boost, Virtualizer, and Loudness Boost.",
                    "Added Crossfade between songs, with a Fade mode and an Overlap mode. You can set the length from 1 to 12 seconds.",
                    "Added Direct Volume Control.",
                    "Added audio output info (Signal Path) so you can see how your audio is being processed and where it's going.",
                    "Fixed ReplayGain not being applied correctly.",
                    "Duet LRC lyrics now have an outline so dark-colored lyrics stay readable.",
                    "Fixed scrolling on album, artist, and playlist screens, and the top bar now stays pinned while you scroll.",
                    "Cleaned up the app's code: removed unused code and files, and fixed a large number of warnings for better stability and a smaller app."
                )
            ),
            ReleaseNoteEntry(
                version = "1.3.1",
                notes = listOf(
                    "Fluid UI revamp: screens now slide with a parallax effect instead of just switching.",
                    "The mini player's album art, title, and artist now morph into the Now Playing screen, and back again.",
                    "Library tabs slide in the direction you move, and albums, artists, and playlists grow in when opened.",
                    "The play/pause button morphs between its two shapes, the heart and shuffle/repeat buttons pop when toggled, and menus open item by item.",
                    "Library scanning is faster while still picking up every change.",
                    "The library no longer reloads when you minimize Now Playing.",
                    "Fixed a black screen that could appear after pressing back several times quickly.",
                    "You can now edit Navidrome playlists from AuralArc: create, rename, and delete playlists, add songs from any song menu, and remove songs from a playlist.",
                    "Navidrome Diagnostics now has a Run Diagnostics button: ping speed, download speed, server version, phone connection strength, your server's library size, and how much space Navidrome data uses on your phone.",
                    "Added basic home screen widgets in three sizes: Small, Medium, and Large.",
                    "Widgets show album art and the current song, with play/pause, previous, next, shuffle, and repeat controls.",
                    "Widgets now resize properly: the album art, text, and controls scale to fit whatever size you make them.",
                    "These widgets will be updated, revamped, and improved with future releases."
                )
            ),
            ReleaseNoteEntry(
                version = "1.3",
                notes = listOf(
                    "Material 3 redesign: the whole app now uses Material 3 for a more consistent look.",
                    "Liked Songs: tap the heart on any song to add it to the built-in Liked Songs playlist.",
                    "Importing an M3U playlist named \"Liked Songs\" now fills the built-in Liked Songs playlist.",
                    "Autoplay: when your queue ends, AuralArc keeps playing songs similar to what you were listening to. You can turn it off in Settings.",
                    "CD Shuffle: shuffle your albums while each album still plays from first track to last.",
                    "Grid and list views for Albums, Artists, and Playlists.",
                    "Redesigned Driving Mode with larger controls, shuffle, repeat, and a heart button.",
                    "Choose which Bluetooth device opens Driving Mode from Settings > Driving Mode Bluetooth.",
                    "Fixed turning Shuffle off so your songs return to their original order.",
                    "Added Power Saving Mode."
                )
            ),
            ReleaseNoteEntry(
                version = "1.2.4",
                notes = listOf(
                    "Added support for Duet LRC line-by-line color notation.",
                    "Added shuffle and play buttons to album, artist, and playlist headers.",
                    "Added shuffle and play buttons to Songs page."
                )
            ),
            ReleaseNoteEntry(
                version = "1.2.3",
                notes = listOf(
                    "Fixed the 'smooth' animations and made them more fluid.",
                    "Fixed transitions between app elements.",
                    "Added an initial setup page.",
                    "Added back the import and export M3U capabilities.",
                    "Fixed Navidrome timing out and not loading large music libraries.",
                    "Optimized Navidrome library loading.",
                    "Fixed queue visually jumping to the top when a song is removed or moved around.",
                    "Fixed the app sometimes not saving a song's position when the app is closed.",
                    "Fixed app randomly crashing in the background after a small period of time.",
                    "Optimized library loading.",
                    "Optimized library scanning.",
                    "Optimized and improved lyric scanning to be more reliable.",
                    "Optimized UI and navigation.",
                    "Optimized battery usage.",
                    "Optimized background tasks.",
                    "Optimized app cache size.",
                    "Improved animations, animation speed, and animation jittering.",
                    "Improved app stability.",
                    "Started adding Material3 styling to the app.",
                    "Made AuralArc an externally discoverable music application (to use with KWGT, for example)."
                )
            ),
            ReleaseNoteEntry(
                version = "1.2.2",
                notes = listOf(
                    "Changed app's package name.",
                    "Introduced smooth moving transitions between every page in the app.",
                    "Added a toggle in the Appearance settings to turn animations off.",
                    "Fixed the Today's Picks refreshing every time the tab is changed or reloaded.",
                    "Made the Playlist header smoothly shrink down instead of abruptly shrinking as the playlist is scrolled down.",
                    "Fixed song titles being off-center due to the HD badge. They are now centered."
                )
            ),
            ReleaseNoteEntry(
                version = "1.2.1",
                notes = listOf(
                    "Fixed a bug where some artists' albums would be completely empty.",
                    "Fixed a bug where your Navidrome password would still show up on your keyboard while typing."
                )
            ),
            ReleaseNoteEntry(
                version = "1.2",
                notes = listOf(
                    "This update was a MASSIVE overhaul!",
                    "Fixed playback pausing when Shuffle is toggled or the queue is modified.",
                    "Fixed playback restoration after reopening the app.",
                    "Restored the last played song, queue position, playback position, Shuffle mode, and Repeat mode.",
                    "Restored the last played song in the mini-player while the library is still loading.",
                    "Fixed the playback progress bar starting behind the actual song position.",
                    "Fixed album Play and Shuffle actions. Fixed artist-page Play so music begins playing automatically.",
                    "Improved queue ordering and queue-state restoration. Preserved playback while editing metadata for the currently playing song." ,
                    "Library Organization Fixed albums being separated when songs contain featured artists.",
                    "Albums are now categorized primarily using Album Artist rather than every credited track artist." ,
                    "Replaced the old Library “View” card with a horizontal selector for:",
                    " - Songs",
                    "- Albums",
                    "- Artists",
                    "- Playlists",
                    "The Library now remembers the most recently selected category.",
                    "Removed the fixed “Default Library Tab” setting.",
                    "Improved album and artist browsing.",
                    "Added release-date sorting.",
                    "Improved library startup caching so saved songs appear before a full refresh finishes.",
                    "Only the currently selected library source is refreshed during startup.",
                    "Cleaned up the Search page and search-result layout.",
                    "Added more reliable local and Navidrome library caching.",
                    " ",
                    "The app now remembers whether the user was last viewing Home, Search, or Library.",
                    "AuralArc reopens to the last-used main tab instead of always opening Home.",
                    "Returning from Now Playing restores the previous screen instead of resetting the Library.",
                    "Album, artist, playlist, and Search states are preserved while navigating to other screens.",
                    "Search text and results are preserved when returning from Now Playing.",
                    "Android Back no longer forces Search or Library back to Home before exiting.",
                    "The currently selected Library category is stored between app launches.",
                    "Improve live rotation into landscape and make the foreground system navigation bar transparent without placing controls underneath it.",
                    " ",
                    "Fixed Add Album to Playlist so the complete album is added.",
                    "Removed Add Artist to Playlist.",
                    "Removed inappropriate Add Album to Playlist and Play Next actions from individual-song and Now Playing menus while preserving them where applicable.",
                    "Removed M3U playlist import and export.",
                    "Added automatic playlist artwork.",
                    "Added manually selected playlist artwork.",
                    "Improved playlist artwork display.",
                    "Improved playlist ordering and playlist menus.",
                    "Added an improved collapsing playlist header.",
                    "Replaced the playlist creation “New” button with a centered + button.",
                    " ",
                    "Redesigned and cleaned up the Now Playing interface.",
                    "Improved the Now Playing artwork and information layout.",
                    "Added centered title and HD-badge presentation.",
                    "Added detailed audio-quality information below the progress controls.",
                    "Improved playback control spacing and sizing.",
                    "Improved album Play, Shuffle, and Repeat behavior.",
                    "Improved notification and MediaSession playback synchronization.",
                    "Added smoother interface transitions.",
                    "Improved handling of long song titles with slowly oscillating marquee text.",
                    "Improved portrait and landscape layouts.",
                    " ",
                    "Added synchronized LRC lyrics.",
                    "Added lyric seeking by selecting a synced lyric line.",
                    "Added a compact lyrics preview on the Now Playing screen.",
                    "Added smoother automatic lyric scrolling.",
                    "Improved active-line tracking.",
                    "Added support for picked lyrics folders.",
                    "Added automatic discovery of lyrics from default and user-selected folders.",
                    "Added brand-new filetype Duet LRC support using .dlrc files.",
                    "Added standard and custom LRC metadata parsing.",
                    "Added separate two-column duet lyric rendering.",
                    "Added distinct singer colors and shared-line presentation.",
                    "Added a setting to enable or disable Duet LRC support.",
                    "Increased duet lyric text size.",
                    "Fixed a Duet LRC parser crash caused by regular-expression escaping.",
                    "Improved full-screen and preview lyric layouts.",
                    " ",
                    "Moved Listening Stats access from Settings to the main toolbar.",
                    "Added Weekly, Monthly, Yearly, and All Time filters.",
                    "Added total listening time.",
                    "Added counted-play totals.",
                    "Added completed-play totals.",
                    "Added skip totals.",
                    "Added unique-track totals.",
                    "Added Top 5 Songs.",
                    "Added Top 5 Artists.",
                    "Added Top 5 Albums.",
                    "Added genre-based listening statistics.",
                    "Added genre percentages based on listening duration.",
                    "Added genre metadata support for:",
                    "- Local MediaStore songs",
                    "Preserved existing all-time listening totals.",
                    "Removed the old Recently Played section from Listening Stats.",
                    "Removed the Reset Listening Stats control.",
                    "Track Metadata Editing",
                    "Added a metadata editor to the Track Info screen.",
                    "Added editing support for:",
                    "- Title",
                    "- Artist",
                    "- Album",
                    "- Album Artist",
                    "- Genre",
                    "-Year",
                    "-Track Number",
                    "- Disc Number",
                    " ",
                    "Added Android MediaStore write-approval handling.",
                    "Added write support for picked-folder/SAF tracks.",
                    "Added clear read-only handling for Navidrome tracks.",
                    "Added temporary-copy editing to reduce the risk of damaging the original audio file.",
                    "Added original-file restoration when final write-back fails.",
                    "Updated the Library, queue, Track Info, Now Playing, and cached library after metadata changes.",
                    "Prevented metadata editing from restarting or pausing the currently playing track.",
                    " ",
                    "Added Add Album Artwork to local albums that do not already have artwork.",
                    "Added image selection for album artwork.",
                    "Added batch artwork embedding across every writable song in an album.",
                    "Added MP3, FLAC, Vorbis/OGG, and other supported tag-format handling.",
                    "Fixed Android Jaudiotagger artwork writing failures for FLAC and Vorbis files.",
                    "Added temporary-file validation before replacing original songs.",
                    "Added cached artwork clearing and re-extraction after an edit.",
                    "The artwork option automatically disappears once the album has artwork.",
                    "Added reporting for:",
                    "- Successfully updated tracks",
                    "- Read-only tracks",
                    "- Failed tracks",
                    " ",
                    "Expanded Track Info into separate sections for:",
                    "- Audio Quality",
                    "- File",
                    "- Source",
                    "- Technical Information",
                    "Added more detailed codec, bitrate, sample-rate, bit-depth, channel, file-size, and source information.",
                    "Added HD badges for qualifying high-resolution tracks.",
                    "Improved detailed duration formatting.",
                    "Added Genre to track metadata and library scanning.",
                    " ",
                    "Added expandable release notes.",
                    "Cleaned up the Appearance settings.",
                    "Removed obsolete Library default-tab controls.",
                    "Removed obsolete song-duration row controls.",
                    "Improved toolbar icon placement.",
                    "Improved card sizing, spacing, and visual consistency.",
                    "Improved animation timing throughout the app.",
                    "Improved error and loading messages.",
                    "Display 'Artist • Album' on song rows everywhere, including playlists and queues.",
                    "Fix long-title marquee text so the first character is never initially clipped.",
                )
            ),
            ReleaseNoteEntry(
                version = "1.1",
                notes = listOf(
                    "No release notes."
                )
            ),
            ReleaseNoteEntry(
                version = "1.0",
                notes = listOf(
                    "Initial release."
                )
            )
        )

    fun forVersion(
        version: String
    ): ReleaseNoteEntry? {
        return entries.firstOrNull {
            it.version == version
        }
    }
}

@Composable
fun ReleaseNoteBullets(
    notes: List<String>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(
            6.dp
        )
    ) {
        notes.forEach { note ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = AuralArcStyle.PurpleBright
                )

                Spacer(
                    modifier = Modifier.width(
                        9.dp
                    )
                )

                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AuralArcStyle.TextSecondary,
                    modifier = Modifier.weight(
                        1f
                    )
                )
            }
        }
    }
}