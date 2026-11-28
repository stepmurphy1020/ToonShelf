<p align="center">
  <img src="docs/icon/icon-preview.png" width="128" alt="ToonShelf icon: books on a shelf">
</p>

<h1 align="center">ToonShelf</h1>

<p align="center">
  A personal, offline-first Android app for logging every manhwa, manhua, manga and webtoon you read,
  and every anime, show and movie you watch, without the same title ever showing up twice.
</p>

<p align="center">
  <a href="../../releases/latest"><b>⬇ Download the latest APK</b></a>
</p>

---

## Features

- **Read and Watch tabs.** Comics on one, anime / shows / movies on the other. Progress in chapters or
  episodes, scores in half points, reviews, reading links, "+1" from the list.
- **No duplicates.** Every title is matched against every alternate title on your shelf (and against
  MangaDex / AniList / MyAnimeList ids), so *Solo Leveling* and *Na Honjaman Level Up* are one entry —
  while separate seasons stay separate.
- **Smart import.** Paste or open a list from a notes app, CSV, JSON or a MyAnimeList export, or pull your
  public MyAnimeList list by username, or bring in your MangaDex library (statuses, follows, ratings and last chapter
  read) with a free MangaDex personal API client. Everything is previewed before anything is saved.
- **Covers, alternate titles, genres and episode lengths, filled in for you** from MangaDex, AniList,
  MangaUpdates, Kitsu, MyAnimeList, TMDB and TVmaze. Only exact title matches are applied automatically;
  near misses wait for you to confirm.
- **New chapter and episode alerts.** A daily check of what you're reading (MangaDex, MangaUpdates) and watching
  (TVmaze) tags titles with something new, and can send you a notification.
- **Stats, MyAnimeList style.** Days watched, chapters read, mean score, score distribution, status
  breakdown, top genres and all your reviews.
- **Friends.** Share your shelf as a file, or keep a shared file in Google Drive updated so friends always see
  your latest list and stats. Their shelves are read-only and never mix into yours.
- **Backups you don't have to think about.** A backup file in Google Drive kept up to date, Android's own
  Google backup, and a plain export.
- **Collection tab for trading cards.** Binders, card search with images and market prices for **Pokémon**, **Magic**,
  **Yu-Gi-Oh!** and **One Piece**, plus Naruto, sports and anything else by hand with your own photo. Finish, condition,
  copies, graded slabs (PSA, BGS, CGC…), what you paid, collection value, wishlist and set completion. Import CSV
  exports from ManaBox, Collectr, CollX, TCGplayer and spreadsheets, or read a public Dex profile straight from its link.
  Prices refresh daily.
- **Expansions, Pokédex and rarities.** Browse every set of Pokémon, Magic, Yu-Gi-Oh! and One Piece with your
  completion, open a set to see which cards you're missing, fill a Pokédex with the Pokémon you have cards of, and see
  how many cards of each rarity you own. Pick the games you collect in Settings.
- **Card prices over time.** Price history charts for each card and the whole collection, the biggest price moves
  over 7 and 30 days, and alerts when a card rises or falls to a price you set.
- **Trading.** Mark cards up for trade, share your trade list, and see which of a friend's trade cards are on your
  wishlist (and which of yours are on theirs).
- **Decks and Pokédex folders.** Deck lists with copy counts, what you own and what's missing, the size rule for each
  game and test hands; Pokédex folders with one slot per Pokémon. Binders can have an icon, a fixed number of pages,
  a skipped first page, progress tracking and be kept private from friends.
- **Binders, smart folders and groups.** Binders show as real pocket pages (4, 9 or 12 per page) where you choose
  each card's pocket and the cover. Smart folders fill themselves from rules (a game, name, set, rarity, finish,
  language, graded or raw, a value range). Groups hold binders and smart folders.
- **Card scanner.** Point the camera at a card: its name, number or set code is read on the phone and looked up,
  so adding a stack is tap, tap, next. Point it at a PSA slab label and the cert is looked up with PSA.
- **Seven themes:** Pastel Light, Pastel Dark, Paper & Ink, Retro Arcade, Green Screen, Screentone and Field Scanner, with your shelf as a list or as a grid of
  posters that carry status, score, progress and +1 on the cover.

## Install

1. Open the [latest release](../../releases/latest) on your phone and download `ToonShelf-x.y.apk`.
2. Open the file. If Android asks, allow installs from your browser or file manager.
3. Tap **Install**. Play Protect may warn about an app from outside the Play Store; choose **Install anyway**.

Later versions install over the top and keep your shelf. Requires Android 8.0 or newer.

> **Installed an early test build?** Builds from before 1.5 were signed with a temporary key, so Android
> won't update them in place. Export a backup (Settings › Backup) or set up the Google Drive backup file,
> uninstall, install the new APK, then restore with Settings › Your lists › Import a list.

## Optional keys

Everything works without these; they add lookups.

| Key | What it adds | Where to get it (free, personal use) |
|---|---|---|
| MyAnimeList Client ID | MAL lookups, and importing your MAL list by username | myanimelist.net › Account Settings › API › Create ID (app type *other*) |
| TMDB API key | Movie lookups and a second source for shows | themoviedb.org › Settings › API |
| MangaDex personal client | Importing your MangaDex library | mangadex.org › Settings › API Clients |
| PSA API token | Looking graded PSA slabs up by cert number (100 a day) | psacard.com/publicapi › generate a token |

Keys are stored only on your phone (Settings › Online sources and Settings › Collection).

## Privacy

Your shelf lives on your phone. The app only talks to the internet to look up titles (it sends the title,
nothing else from your list), load covers, and — if you set them up — write your backup or shared shelf
file to the place you picked. The card scanner reads text on the phone (Google's on-device ML Kit); camera
frames are never saved or uploaded, only the name or number it read is searched. There are no accounts, ads or analytics.

## Credits

Info and covers come from [MangaDex](https://mangadex.org), [AniList](https://anilist.co),
[MangaUpdates](https://www.mangaupdates.com), [Kitsu](https://kitsu.app), [MyAnimeList](https://myanimelist.net),
[TMDB](https://www.themoviedb.org) and [TVmaze](https://www.tvmaze.com) (TVmaze data is CC BY-SA).
This product uses the TMDB API but is not endorsed or certified by TMDB.
Card data and images come from [Scryfall](https://scryfall.com), the [Pokémon TCG API](https://pokemontcg.io),
[YGOPRODeck](https://ygoprodeck.com) and [OPTCG API](https://optcgapi.com), and slab details from the [PSA Public API](https://www.psacard.com/publicapi); market prices are estimates from those
sources. Pokémon, Magic: The Gathering, Yu-Gi-Oh! and One Piece Card Game are trademarks of their respective owners.
ToonShelf is not affiliated with any of these sites. Covers and posters belong to their creators and publishers.

Paper & Ink uses [Bricolage Grotesque](https://github.com/ateliertriay/bricolage); Retro Arcade uses
[Pixelify Sans](https://github.com/eifetx/Pixelify-Sans) and [Silkscreen](https://github.com/googlefonts/silkscreen); Green Screen uses
[VT323](https://github.com/phoikoi/VT323) and [Share Tech Mono](https://fonts.google.com/specimen/Share+Tech+Mono); Screentone uses
[Dela Gothic One](https://github.com/syakuzen/DelaGothic); Field Scanner uses [Rubik](https://github.com/googlefonts/rubik)
(all SIL Open Font License 1.1).

## Build it yourself

Requirements: JDK 17+ and the Android SDK (Android Studio works).

```bash
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleRelease     # APK in app/build/outputs/apk/release/
```

Official releases are signed with a private key that is not in this repository. Without it, release builds
are signed with your own debug key, so they install fine but can't update an official install (and vice versa).

The launcher icon is generated by `docs/icon/make_icon.py`.

## License

[MIT](LICENSE) © SplishSplash Games
