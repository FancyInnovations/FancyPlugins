### Changes

- Added support for the Quick Actions key (G). It opens a menu with a button to open the Quick Actions dialog (permission: `fancydialogs.commands.quickactions`)
- Added support for items in the body of a dialog
- Added `afterAction` to dialogs to keep them open (`none`) or show a waiting screen (`wait_for_response`) after a click
- Added the `close_dialog` button action
- Opening a dialog for other players with `/dialog open <dialog> <player>` now requires the `fancydialogs.commands.dialog.open.others` permission in addition to `fancydialogs.commands.dialog.open`

### Bug fixes

- Fixed dialog buttons not working when `close_timeout` is set to `0` (no timeout)
- Fixed actions of the `exitAction` button not being executed
- Fixed dialog files possibly being corrupted if the server crashes while saving them

### API and internal changes

- Added `DialogBodyItem` and `DialogBodyData#item()`. `DialogBodyData#text()` can now be `null`
- Added `DialogAfterAction` and `DialogData#afterAction()`
