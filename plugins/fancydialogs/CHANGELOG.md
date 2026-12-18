### Changes

- Added support for Minecraft 26.4.1
- Dropped support for Minecraft 1.21.6 (minimum version is now 1.21.7)

### Bug fixes

- Fixed missing dialog ID placeholder replacement in the cancellation message when unregistering a dialog
- Fixed log level parsing and feature flag lookups on servers using certain locales
- Fixed version checking via FancySpaces
- Fixed file handle leaks when loading saved dialogs and joined-player cache data
