### Changes

- Added support for Minecraft 26.4.1
- Dropped support for Minecraft 1.21.6 (minimum version is now 1.21.7)
- Added an option to refresh holograms when a player's locale changes (`refresh_holograms_on_locale_change`, disabled by default)
- Added the `performance.cache_hologram_text` option (enabled by default). Disabling it allows text and placeholder updates at intervals shorter than one second, at the cost of increased CPU usage

### Bug fixes

- Fixed a startup error caused by a cyclic dependency between the plugin and its file storage
- Fixed commands, tab completion, and hologram data parsing on servers using certain locales
- Fixed item holograms on Minecraft 26.3 and 26.4.1
- Fixed version checking via FancySpaces

### Performance improvements

- Reduced memory allocations by caching plugin and logger references

### API and internal changes

- Added `HologramConfiguration#isRefreshHologramsOnLocaleChangeEnabled()`
- Added `HologramConfiguration#isTextCacheEnabled()`
