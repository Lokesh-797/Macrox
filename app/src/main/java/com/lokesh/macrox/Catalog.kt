package com.lokesh.macrox

/**
 * Full Macrox catalog organized by category (mirroring reference images 3–10,
 * with all MacroDroid references renamed to Macrox).
 * Existing working engine types reuse their original enum names so saved macros stay compatible.
 */
data class CatalogItem(
    val type: String,
    val title: String,
    val category: String,
    val input: Input = Input.NONE,
    val needsAccessibility: Boolean = false,
)

object Catalog {
    val triggerCategories: List<String> = listOf(
        "Applications",
        "Battery/Power",
        "Call/SMS",
        "Connectivity",
        "Date/Time",
        "Device Events",
        "Location",
        "Macrox Specific",
        "Sensors",
        "User Input",
    )

    val triggers: List<CatalogItem> = listOf(
        // Applications
        CatalogItem("TRG_ACCESSIBILITY_STATE", "Accessibility Service State", "Applications"),
        CatalogItem("TRG_APP_ACTIVITY", "App Activity Launched/Closed", "Applications", Input.APP),
        CatalogItem("TRG_APP_INSTALL", "App Install/Remove/Update", "Applications"),
        CatalogItem("TRG_APP_LAUNCHED", "Application Launched/Closed", "Applications", Input.APP),
        CatalogItem("TRG_FILE_SHARED", "File Shared to Macrox", "Applications"),
        CatalogItem("TRG_ICON_LONG_PRESS", "Macrox Icon Long Press Shortcut", "Applications"),
        CatalogItem("TRG_MEDIA_TRACK", "Media Track Changed", "Applications"),
        CatalogItem("TRG_POPUP_MESSAGE", "Popup Message", "Applications"),
        CatalogItem("TRG_SCREEN_CONTENT", "Screen Content", "Applications", Input.TEXT, needsAccessibility = true),
        CatalogItem("TRG_SCREENSHOT_CONTENT", "Screenshot Content", "Applications", Input.TEXT),
        CatalogItem("TRG_SPOTIFY", "Spotify", "Applications"),
        CatalogItem("TRG_PLUGIN", "Tasker/Locale Plugin", "Applications"),
        CatalogItem("TRG_TEXT_SHARED", "Text Shared to Macrox", "Applications"),
        CatalogItem("TRG_UI_CLICK", "UI Click", "Applications", Input.TEXT, needsAccessibility = true),

        // Battery/Power
        CatalogItem(Trigger.BATTERY_BELOW.name, "Battery drops to", "Battery/Power", Input.PERCENT),
        CatalogItem(Trigger.BATTERY_ABOVE.name, "Battery reaches", "Battery/Power", Input.PERCENT),
        CatalogItem("TRG_BATTERY_LEVEL", "Battery Level", "Battery/Power", Input.PERCENT),
        CatalogItem("TRG_BATTERY_SAVER", "Battery Saver State", "Battery/Power"),
        CatalogItem("TRG_BATTERY_TEMP", "Battery Temperature", "Battery/Power", Input.PERCENT),
        CatalogItem("TRG_POWER_BUTTON_TOGGLE", "Power Button Toggle", "Battery/Power"),
        CatalogItem(Trigger.POWER_ON.name, "Power Connected", "Battery/Power"),
        CatalogItem(Trigger.POWER_OFF.name, "Power Disconnected", "Battery/Power"),

        // Call/SMS
        CatalogItem("TRG_CALL_ACTIVE", "Call Active", "Call/SMS"),
        CatalogItem("TRG_CALL_ENDED", "Call Ended", "Call/SMS"),
        CatalogItem("TRG_CALL_INCOMING", "Call Incoming", "Call/SMS"),
        CatalogItem("TRG_CALL_MISSED", "Call Missed", "Call/SMS"),
        CatalogItem("TRG_CALL_OUTGOING", "Call Outgoing", "Call/SMS"),
        CatalogItem("TRG_DIAL_NUMBER", "Dial Phone Number", "Call/SMS", Input.TEXT),
        CatalogItem("TRG_SMS_RECEIVED", "SMS Received", "Call/SMS", Input.TEXT),
        CatalogItem("TRG_SMS_SENT", "SMS Sent", "Call/SMS"),

        // Connectivity
        CatalogItem("TRG_ANDROID_WEAR", "Android Wear", "Connectivity"),
        CatalogItem("TRG_BLUETOOTH_EVENT", "Bluetooth Event", "Connectivity"),
        CatalogItem("TRG_DATA_CHANGE", "Data Connectivity Change", "Connectivity"),
        CatalogItem("TRG_EMAIL_RECEIVED", "Email Received", "Connectivity"),
        CatalogItem("TRG_HTTP_REQUEST", "HTTP Server Request", "Connectivity", Input.TEXT),
        CatalogItem(Trigger.HEADPHONES_ON.name, "Headphones Inserted", "Connectivity"),
        CatalogItem(Trigger.HEADPHONES_OFF.name, "Headphones Removed", "Connectivity"),
        CatalogItem("TRG_HOTSPOT", "Hotspot Enabled/Disabled", "Connectivity"),
        CatalogItem("TRG_IP_CHANGE", "IP Address Change", "Connectivity"),
        CatalogItem("TRG_MOBILE_SERVICE", "Mobile Service Status", "Connectivity"),
        CatalogItem("TRG_ROAMING", "Roaming Started/Stopped", "Connectivity"),
        CatalogItem("TRG_USB_DEVICE", "USB Device Connect/Disconnect", "Connectivity"),
        CatalogItem("TRG_USB_TETHER", "USB Tethering", "Connectivity"),
        CatalogItem("TRG_VPN_CHANGE", "VPN State Change", "Connectivity"),
        CatalogItem("TRG_WEAR_COMPLICATION", "Wear OS Complication Click", "Connectivity"),
        CatalogItem("TRG_WEBHOOK", "Webhook (Url)", "Connectivity", Input.TEXT),
        CatalogItem("TRG_WIFI_SSID", "Wifi SSID Transition", "Connectivity", Input.TEXT),
        CatalogItem(Trigger.WIFI_ON.name, "WiFi connected", "Connectivity"),
        CatalogItem(Trigger.WIFI_OFF.name, "WiFi disconnected", "Connectivity"),

        // Date/Time
        CatalogItem("TRG_CALENDAR_EVENT", "Calendar Event", "Date/Time"),
        CatalogItem("TRG_DAY_OF_WEEK_MONTH", "Day of Week/Month", "Date/Time"),
        CatalogItem(Trigger.TIME.name, "Day/Time", "Date/Time", Input.DAY_TIME),
        CatalogItem("TRG_REGULAR_INTERVAL", "Regular Interval", "Date/Time", Input.DURATION),
        CatalogItem("TRG_STOPWATCH", "Stopwatch", "Date/Time"),
        CatalogItem("TRG_SUNRISE_SUNSET", "Sunrise/Sunset", "Date/Time"),

        // Device Events
        CatalogItem("TRG_AIRPLANE_CHANGE", "Airplane Mode Changed", "Device Events"),
        CatalogItem("TRG_AUTO_ROTATE", "Auto Rotate Changed", "Device Events"),
        CatalogItem("TRG_AUTOSYNC_CHANGE", "Autosync Changed", "Device Events"),
        CatalogItem("TRG_CLIPBOARD_CHANGE", "Clipboard Change", "Device Events"),
        CatalogItem("TRG_DARK_THEME", "Dark Theme Change", "Device Events"),
        CatalogItem("TRG_DAYDREAM", "Daydream On/Off", "Device Events"),
        CatalogItem(Trigger.BOOT.name, "Device Boot", "Device Events"),
        CatalogItem("TRG_DEVICE_DOCK", "Device Docked/Undocked", "Device Events"),
        CatalogItem(Trigger.UNLOCK.name, "Device Unlocked", "Device Events"),
        CatalogItem("TRG_FAILED_LOGIN", "Failed Login Attempt", "Device Events"),
        CatalogItem("TRG_FILE_CHANGED", "File Changed", "Device Events", Input.TEXT),
        CatalogItem("TRG_GPS_CHANGE", "GPS Enabled/Disabled", "Device Events"),
        CatalogItem("TRG_INTENT_RECEIVED", "Intent Received", "Device Events", Input.TEXT),
        CatalogItem("TRG_LOGCAT", "Logcat Message", "Device Events", Input.TEXT),
        CatalogItem("TRG_MUSIC_PLAYING", "Music/Sound Playing", "Device Events"),
        CatalogItem("TRG_NFC_STATE", "NFC Enabled State", "Device Events"),
        CatalogItem("TRG_NFC_TAG", "NFC Tag", "Device Events"),
        CatalogItem("TRG_NOTIFICATION", "Notification", "Device Events", Input.TEXT),
        CatalogItem("TRG_PHOTO_TAKEN", "Photo Taken", "Device Events"),
        CatalogItem("TRG_DND_CHANGE", "Priority Mode/Do Not Disturb", "Device Events"),
        CatalogItem("TRG_SIM_CHANGE", "SIM Card Change", "Device Events"),
        CatalogItem(Trigger.SCREEN_ON.name, "Screen On", "Device Events"),
        CatalogItem(Trigger.SCREEN_OFF.name, "Screen Off", "Device Events"),
        CatalogItem("TRG_SILENT_MODE", "Silent Mode Enabled/Disabled", "Device Events"),
        CatalogItem("TRG_SYS_SETTING", "System Setting Change", "Device Events", Input.TEXT),
        CatalogItem("TRG_TORCH_CHANGE", "Torch On/Off", "Device Events"),
        CatalogItem("TRG_WORK_PROFILE", "Work Profile", "Device Events"),

        // Location
        CatalogItem("TRG_CELL_TOWER", "Cell Tower Change", "Location"),
        CatalogItem("TRG_GEOFENCE", "Geofence", "Location"),
        CatalogItem("TRG_LOCATION", "Location", "Location"),
        CatalogItem("TRG_WEATHER", "Weather", "Location"),

        // Macrox Specific
        CatalogItem("TRG_EMPTY", "Empty Trigger", "Macrox Specific"),
        CatalogItem("TRG_MACRO_ENABLED", "Macro Enabled", "Macrox Specific"),
        CatalogItem("TRG_MACRO_FINISHED", "Macro Finished", "Macrox Specific"),
        CatalogItem("TRG_MACROX_DRAWER", "Macrox Drawer Open/Close", "Macrox Specific"),
        CatalogItem("TRG_MACROX_ENABLED", "Macrox Enabled", "Macrox Specific"),
        CatalogItem("TRG_MACROX_INIT", "Macrox Initialised", "Macrox Specific"),
        CatalogItem("TRG_MACROX_MODE", "Macrox Mode Change", "Macrox Specific"),
        CatalogItem("TRG_MACROX_VAR", "Macrox Variable Change", "Macrox Specific", Input.TEXT),
        CatalogItem("TRG_NOTIF_BAR_BTN", "Notification Bar Button", "Macrox Specific"),
        CatalogItem("TRG_QUICK_TILE", "Quick Settings Tile", "Macrox Specific"),
        CatalogItem("TRG_SYS_LOG_ENTRY", "System Log Entry", "Macrox Specific"),

        // Sensors
        CatalogItem("TRG_ACTIVITY_REC", "Activity Recognition", "Sensors"),
        CatalogItem("TRG_FLIP_DEVICE", "Flip Device", "Sensors"),
        CatalogItem("TRG_LIGHT_SENSOR", "Light Sensor", "Sensors", Input.PERCENT),
        CatalogItem("TRG_PROXIMITY", "Proximity Sensor", "Sensors"),
        CatalogItem("TRG_ORIENTATION", "Screen Orientation", "Sensors"),
        CatalogItem("TRG_SHAKE", "Shake Device", "Sensors"),
        CatalogItem("TRG_SLEEP", "Sleep", "Sensors"),

        // User Input
        CatalogItem("TRG_FINGERPRINT", "Fingerprint Gesture", "User Input"),
        CatalogItem("TRG_FLOATING_BTN", "Floating Button", "User Input"),
        CatalogItem("TRG_ASSISTANT", "Google Assistant", "User Input"),
        CatalogItem("TRG_HOME_LONG_PRESS", "Home Button Long Press", "User Input"),
        CatalogItem("TRG_MEDIA_BTN", "Media Button Pressed", "User Input"),
        CatalogItem("TRG_MEDIA_BTN_V2", "Media Button V2", "User Input"),
        CatalogItem("TRG_POWER_LONG_PRESS", "Power Button Long Press", "User Input"),
        CatalogItem("TRG_SHORTCUT_LAUNCH", "Shortcut Launched", "User Input"),
        CatalogItem("TRG_SWIPE_SCREEN", "Swipe Screen", "User Input", needsAccessibility = true),
        CatalogItem("TRG_VOL_LONG_PRESS", "Volume Button Long Press", "User Input"),
        CatalogItem("TRG_VOL_PRESSED", "Volume Button Pressed", "User Input"),
        CatalogItem("TRG_WIDGET_BTN", "Widget Button", "User Input"),
    )

    val actionCategories: List<String> = listOf(
        "Applications",
        "Camera/Photo",
        "Conditions/Loops",
        "Connectivity",
        "Date/Time",
        "Device Actions",
        "Device Settings",
        "Files",
        "Location",
        "Logging",
        "Macrox Specific",
        "Macros",
        "Media",
        "Messaging",
        "Notification",
        "Phone",
        "Screen",
        "Variables",
        "Volume",
        "Web Interactions",
    )

    val actions: List<CatalogItem> = listOf(
        // Applications
        CatalogItem("ACT_APP_ENABLE", "App Enable/Disable", "Applications", Input.APP),
        CatalogItem("ACT_CLEAR_APP_DATA", "Clear App Data", "Applications", Input.APP),
        CatalogItem("ACT_GET_INSTALLED_APPS", "Get Installed Apps", "Applications"),
        CatalogItem("ACT_JAVA_CODE", "Java Code", "Applications", Input.TEXT),
        CatalogItem("ACT_JS_CODE", "JavaScript Code", "Applications", Input.TEXT),
        CatalogItem("ACT_KILL_APP", "Kill Application", "Applications", Input.APP),
        CatalogItem("ACT_KILL_BG", "Kill Background Process", "Applications", Input.APP),
        CatalogItem("ACT_LAUNCH_ACTIVITY", "Launch App Activity", "Applications", Input.TEXT),
        CatalogItem(Action.OPEN_APP.name, "Launch Application", "Applications", Input.APP),
        CatalogItem("ACT_LAUNCH_SHORTCUT", "Launch Shortcut", "Applications"),
        CatalogItem(Action.OPEN_URL.name, "Open Website", "Applications", Input.TEXT),
        CatalogItem("ACT_SHELL_SCRIPT", "Shell Script", "Applications", Input.TEXT),
        CatalogItem("ACT_PLUGIN", "Tasker/Locale Plugin", "Applications"),

        // Camera/Photo
        CatalogItem("ACT_CAMERA_TOGGLE", "Camera Enable/Disable", "Camera/Photo"),
        CatalogItem("ACT_GEN_QR", "Generate QR Code", "Camera/Photo", Input.TEXT),
        CatalogItem("ACT_OPEN_LAST_PHOTO", "Open Last Photo", "Camera/Photo"),
        CatalogItem("ACT_SHARE_LAST_PHOTO", "Share Last Photo", "Camera/Photo"),
        CatalogItem("ACT_TAKE_PICTURE", "Take Picture", "Camera/Photo"),
        CatalogItem("ACT_TAKE_SCREENSHOT", "Take Screenshot", "Camera/Photo", needsAccessibility = true),

        // Conditions/Loops
        CatalogItem("ACT_BREAK_LOOP", "Break From Loop", "Conditions/Loops"),
        CatalogItem("ACT_CONFIRM_NEXT", "Confirm Next", "Conditions/Loops", Input.TEXT),
        CatalogItem("ACT_CONTINUE_LOOP", "Continue Loop", "Conditions/Loops"),
        CatalogItem("ACT_GOTO", "Goto", "Conditions/Loops", Input.TEXT),
        CatalogItem("ACT_IF_CONFIRMED", "If Confirmed Then", "Conditions/Loops", Input.TEXT),
        CatalogItem("ACT_IF_CLAUSE", "If clause", "Conditions/Loops"),
        CatalogItem("ACT_ITERATE", "Iterate Dictionary/Array", "Conditions/Loops"),
        CatalogItem("ACT_REPEAT", "Repeat actions", "Conditions/Loops"),
        CatalogItem(Action.WAIT.name, "Wait", "Conditions/Loops", Input.DURATION),

        // Connectivity
        CatalogItem("ACT_AIRPLANE", "Airplane Mode On/Off", "Connectivity"),
        CatalogItem("ACT_ANDROID_WEAR", "Android Wear", "Connectivity"),
        CatalogItem("ACT_AUTO_SYNC", "Auto Sync On/Off", "Connectivity"),
        CatalogItem("ACT_BLUETOOTH", "Bluetooth Configure", "Connectivity"),
        CatalogItem("ACT_CONNECTIVITY_CHECK", "Connectivity Check", "Connectivity"),
        CatalogItem("ACT_HOTSPOT", "Hotspot On/Off", "Connectivity"),
        CatalogItem(Action.MOBILE_DATA_ON.name, "Mobile Data On", "Connectivity"),
        CatalogItem(Action.MOBILE_DATA_OFF.name, "Mobile Data Off", "Connectivity"),
        CatalogItem("ACT_NFC", "NFC Enable/Disable", "Connectivity"),
        CatalogItem("ACT_SYNC_ACCOUNT", "Sync Account", "Connectivity"),
        CatalogItem("ACT_USB_TETHER", "USB Tethering", "Connectivity"),
        CatalogItem("ACT_WEAR_COMPLICATION", "Wear OS Complication", "Connectivity"),
        CatalogItem("ACT_WIFI_CONFIG", "Wifi Configure", "Connectivity"),
        CatalogItem("ACT_WIFI_SCAN", "Wifi SSID Scan", "Connectivity"),

        // Date/Time
        CatalogItem("ACT_ALARM_CLOCK", "Alarm Clock", "Date/Time", Input.TIME),
        CatalogItem("ACT_SAY_TIME", "Say Current Time", "Date/Time"),
        CatalogItem("ACT_STOPWATCH", "Stopwatch", "Date/Time"),

        // Device Actions
        CatalogItem("ACT_ANDROID_SHORTCUT", "Android Shortcut", "Device Actions"),
        CatalogItem("ACT_AUTH_USER", "Authenticate User", "Device Actions"),
        CatalogItem("ACT_CAPTURE_CLICK", "Capture Next Click X,Y", "Device Actions", needsAccessibility = true),
        CatalogItem("ACT_CLIPBOARD_REFRESH", "Clipboard Refresh", "Device Actions"),
        CatalogItem("ACT_EXPAND_STATUS", "Expand/Collapse Status Bar", "Device Actions", needsAccessibility = true),
        CatalogItem(Action.COPY.name, "Fill Clipboard", "Device Actions", Input.TEXT),
        CatalogItem("ACT_SET_LIGHT_LEVEL", "Set Light Level", "Device Actions", Input.PERCENT),
        CatalogItem("ACT_INPUT_KEY", "Input Key Event", "Device Actions", Input.TEXT),
        CatalogItem("ACT_HOME", "Launch Home Screen", "Device Actions"),
        CatalogItem(Action.PIN_UNLOCK.name, "PIN Unlock", "Device Actions", Input.PIN, needsAccessibility = true),
        CatalogItem("ACT_BACK_BTN", "Press Back Button", "Device Actions", needsAccessibility = true),
        CatalogItem("ACT_REBOOT", "Reboot/Power Off", "Device Actions"),
        CatalogItem("ACT_SAMSUNG_ROUTINES", "Samsung Routines", "Device Actions"),
        CatalogItem("ACT_SEND_INTENT", "Send Intent", "Device Actions", Input.TEXT),
        CatalogItem("ACT_SHARE_TEXT", "Share Text", "Device Actions", Input.TEXT),
        CatalogItem(Action.SPEAK.name, "Speak Text", "Device Actions", Input.TEXT),
        CatalogItem(Action.TORCH_ON.name, "Torch On", "Device Actions"),
        CatalogItem(Action.TORCH_OFF.name, "Torch Off", "Device Actions"),
        CatalogItem(Action.UI_CLICK.name, "UI Interaction: Click", "Device Actions", Input.POINT, needsAccessibility = true),
        CatalogItem(Action.UI_CLICK_TEXT.name, "UI Interaction: Click (Retry)", "Device Actions", Input.TEXT, needsAccessibility = true),
        CatalogItem(Action.VIBRATE.name, "Vibrate", "Device Actions"),
        CatalogItem("ACT_VOICE_INPUT", "Voice Input", "Device Actions"),
        CatalogItem("ACT_VOICE_SEARCH", "Voice Search", "Device Actions"),

        // Device Settings
        CatalogItem("ACT_A11Y_SERVICE", "Accessibility Service", "Device Settings"),
        CatalogItem("ACT_AMBIENT_DISPLAY", "Ambient Display", "Device Settings"),
        CatalogItem("ACT_AUTO_ROTATE", "Auto Rotate On/Off", "Device Settings"),
        CatalogItem("ACT_BATTERY_SAVER", "Battery Saver", "Device Settings"),
        CatalogItem("ACT_CAR_MODE", "Car Mode", "Device Settings"),
        CatalogItem("ACT_CONFIG_TILE", "Configure Quick Tile", "Device Settings"),
        CatalogItem("ACT_DARK_THEME", "Dark Theme", "Device Settings"),
        CatalogItem("ACT_DEMO_MODE", "Demo Mode", "Device Settings"),
        CatalogItem("ACT_DISPLAY_DENSITY", "Display Density", "Device Settings", Input.TEXT),
        CatalogItem("ACT_FONT_SCALE", "Font Scale", "Device Settings", Input.TEXT),
        CatalogItem("ACT_IMMERSIVE", "Immersive Mode", "Device Settings"),
        CatalogItem("ACT_KEYBOARD_DEFAULT", "Keyboard - Set Default", "Device Settings"),
        CatalogItem("ACT_KEYBOARD_PROMPT", "Keyboard Prompt", "Device Settings"),
        CatalogItem("ACT_SECURE_SETTINGS", "Secure Settings", "Device Settings", Input.TEXT),
        CatalogItem("ACT_DIGITAL_ASSISTANT", "Set Digital Assistant", "Device Settings"),
        CatalogItem("ACT_SET_SCREEN_LOCK", "Set Screen Lock", "Device Settings"),
        CatalogItem("ACT_SET_WALLPAPER", "Set Wallpaper", "Device Settings"),
        CatalogItem("ACT_SYSTEM_SETTING", "System Setting", "Device Settings", Input.TEXT),

        // Files
        CatalogItem("ACT_CREATE_CHART", "Create Chart", "Files"),
        CatalogItem("ACT_FILE_OP_ALL", "File Operation (All File Access)", "Files"),
        CatalogItem("ACT_FILE_OP_SAF", "File Operation (Storage Framework)", "Files"),
        CatalogItem("ACT_OPEN_FILE", "Open File", "Files", Input.TEXT),
        CatalogItem("ACT_READ_FILE", "Read from File", "Files", Input.TEXT),
        CatalogItem("ACT_WRITE_FILE", "Write to File", "Files", Input.TEXT),

        // Location
        CatalogItem("ACT_FORCE_LOC", "Force Location Update", "Location"),
        CatalogItem("ACT_GPS_TOGGLE", "GPS Enable/Disable", "Location"),
        CatalogItem("ACT_LOCATION_MODE", "Location Mode", "Location"),
        CatalogItem("ACT_LOC_RATE", "Set Location Update Rate", "Location"),
        CatalogItem("ACT_SHARE_LOC", "Share Location", "Location"),

        // Logging
        CatalogItem("ACT_CAL_ADD", "Calendar - Add Event", "Logging", Input.TEXT),
        CatalogItem("ACT_CLEAR_LOG", "Clear Log", "Logging"),
        CatalogItem("ACT_EXPORT_LOG", "Export Log", "Logging"),
        CatalogItem("ACT_GET_CAL_EVENTS", "Get Calendar Events", "Logging"),
        CatalogItem(Action.LOG_MESSAGE.name, "Log Event", "Logging", Input.TEXT),
        CatalogItem("ACT_OPEN_LOG", "Open Macrox Log", "Logging"),

        // Macrox Specific
        CatalogItem("ACT_ACTION_GROUP", "Action Group", "Macrox Specific"),
        CatalogItem("ACT_CLEAR_DIALOG", "Clear Macrox Dialog", "Macrox Specific"),
        CatalogItem("ACT_DISABLE_MACROX", "Disable Macrox", "Macrox Specific"),
        CatalogItem("ACT_DISPLAY_SCENE", "Display Custom Scene", "Macrox Specific"),
        CatalogItem("ACT_EMPTY", "Empty Action", "Macrox Specific"),
        CatalogItem("ACT_TOGGLE_CATEGORIES", "Enable/Disable Categories", "Macrox Specific"),
        CatalogItem("ACT_TOGGLE_TRIGGER", "Enable/Disable Trigger", "Macrox Specific"),
        CatalogItem("ACT_EXPORT_MACROS", "Export macros", "Macrox Specific"),
        CatalogItem("ACT_FLOATING_BTN", "Floating Button Configure", "Macrox Specific"),
        CatalogItem("ACT_FLOATING_TEXT", "Floating Text", "Macrox Specific", Input.TEXT),
        CatalogItem("ACT_HIDE_SCENE", "Hide Custom Scene", "Macrox Specific"),
        CatalogItem("ACT_MACROX_DRAWER", "Macrox Drawer", "Macrox Specific"),
        CatalogItem("ACT_MACROX_SETTINGS", "Macrox Settings", "Macrox Specific"),
        CatalogItem("ACT_OPTION_DIALOG", "Option Dialog", "Macrox Specific", Input.TEXT),
        CatalogItem("ACT_OVERLAY_BAR", "Overlay Bar", "Macrox Specific"),
        CatalogItem("ACT_SELECTION_DIALOG", "Selection Dialog", "Macrox Specific"),
        CatalogItem("ACT_BTN_BAR_IMG", "Set Button Bar Image", "Macrox Specific"),
        CatalogItem("ACT_SET_ICON", "Set Macrox Icon", "Macrox Specific"),
        CatalogItem("ACT_SET_MODE", "Set Macrox Mode", "Macrox Specific", Input.TEXT),
        CatalogItem("ACT_SET_NOTIF_TEXT", "Set Macrox Notification Text", "Macrox Specific", Input.TEXT),
        CatalogItem("ACT_SUMMARISE", "Summarise Macros/Action Blocks", "Macrox Specific"),
        CatalogItem("ACT_TRANSLATE", "Translate Text", "Macrox Specific", Input.TEXT),
        CatalogItem("ACT_WAIT_TRIGGER", "Wait Until Trigger", "Macrox Specific"),
        CatalogItem("ACT_WIDGET_MODIFY", "Widget Button Modify", "Macrox Specific"),

        // Macros
        CatalogItem("ACT_ACTION_BLOCK", "Action Block", "Macros"),
        CatalogItem("ACT_CANCEL_MACRO", "Cancel Macro Actions", "Macros"),
        CatalogItem("ACT_DELETE_MACRO", "Delete Macro", "Macros"),
        CatalogItem("ACT_TOGGLE_MACRO", "Enable/Disable Macro", "Macros"),
        CatalogItem("ACT_MACRO_RUN", "Macro Run", "Macros", Input.TEXT),
        CatalogItem("ACT_TERMINATE", "Terminate Running Instance", "Macros"),
        CatalogItem("ACT_WAIT_BEFORE_NEXT", "Wait Before Next Action", "Macros", Input.DURATION),

        // Media
        CatalogItem("ACT_CONTROL_MEDIA", "Control Media", "Media"),
        CatalogItem("ACT_PLAY_SOUND", "Play/Stop Sound", "Media"),
        CatalogItem("ACT_RECORD_MIC", "Record Microphone", "Media"),
        CatalogItem("ACT_RECORD_VIDEO", "Record Video", "Media"),

        // Messaging
        CatalogItem("ACT_SEND_EMAIL", "Send Email", "Messaging", Input.TEXT),
        CatalogItem("ACT_SEND_SMS", "Send SMS", "Messaging", Input.TEXT),
        CatalogItem("ACT_WHATSAPP_SEND", "WhatsApp Send", "Messaging", Input.TEXT),

        // Notification
        CatalogItem("ACT_ANIM_OVERLAY", "Animation Overlay", "Notification"),
        CatalogItem("ACT_CAM_NOTIF_CIRCLE", "Camera Notification Circle", "Notification"),
        CatalogItem("ACT_CLEAR_NOTIFS", "Clear Notifications", "Notification"),
        CatalogItem("ACT_CONFIG_APP_NOTIF", "Configure App Notifications", "Notification"),
        CatalogItem("ACT_BUBBLE_NOTIF", "Display Bubble Notification", "Notification", Input.TEXT),
        CatalogItem("ACT_DISPLAY_DIALOG", "Display Dialog", "Notification", Input.TEXT),
        CatalogItem(Action.NOTIFY.name, "Display Notification", "Notification", Input.TEXT),
        CatalogItem("ACT_EDGE_LIGHT", "Edge Notification Light", "Notification"),
        CatalogItem("ACT_HEADS_UP", "Heads-up Enable/Disable", "Notification"),
        CatalogItem("ACT_NOTIF_INTERACT", "Notification Interaction", "Notification"),
        CatalogItem("ACT_NOTIF_LED", "Notification LED Enable/Disable", "Notification"),
        CatalogItem("ACT_NOTIF_REPLY", "Notification Reply", "Notification", Input.TEXT),
        CatalogItem(Action.TOAST.name, "Popup Message", "Notification", Input.TEXT),
        CatalogItem("ACT_RESTORE_NOTIFS", "Restore Hidden Notifications", "Notification"),
        CatalogItem("ACT_SET_NOTIF_SOUND", "Set Notification Sound", "Notification"),

        // Phone
        CatalogItem("ACT_ANSWER_CALL", "Answer Call", "Phone"),
        CatalogItem("ACT_REJECT_CALL", "Call Reject", "Phone"),
        CatalogItem("ACT_CLEAR_CALL_LOG", "Clear Call Log", "Phone"),
        CatalogItem("ACT_CONTACT_APP", "Contact via App", "Phone"),
        CatalogItem("ACT_GET_CONTACTS", "Get Contacts", "Phone"),
        CatalogItem("ACT_MAKE_CALL", "Make Call", "Phone", Input.TEXT),
        CatalogItem("ACT_OPEN_CALL_LOG", "Open Call Log", "Phone"),
        CatalogItem("ACT_RINGTONE", "Ringtone Configure", "Phone"),

        // Screen
        CatalogItem("ACT_BLOCK_TOUCH", "Block Screen Touches", "Screen"),
        CatalogItem(Action.BRIGHTNESS.name, "Brightness", "Screen", Input.PERCENT),
        CatalogItem("ACT_CHECK_IMG", "Check Image on Screen", "Screen"),
        CatalogItem("ACT_CHECK_PIXEL", "Check Pixel Colour", "Screen"),
        CatalogItem("ACT_CHECK_TEXT_SS", "Check Text In Screenshot", "Screen", Input.TEXT),
        CatalogItem("ACT_CHECK_TEXT_SCR", "Check Text On Screen", "Screen", Input.TEXT, needsAccessibility = true),
        CatalogItem("ACT_DIM_SCREEN", "Dim Screen", "Screen", Input.PERCENT),
        CatalogItem("ACT_FORCE_ROTATION", "Force Screen Rotation", "Screen"),
        CatalogItem("ACT_GET_TEXT_ID", "Get Text From View Id", "Screen", Input.TEXT, needsAccessibility = true),
        CatalogItem("ACT_KEEP_AWAKE", "Keep Device Awake", "Screen"),
        CatalogItem("ACT_READ_QR", "Read QR Code", "Screen"),
        CatalogItem("ACT_READ_SCR", "Read Screen Contents", "Screen", needsAccessibility = true),
        CatalogItem("ACT_READ_SS", "Read Screenshot Contents", "Screen"),
        CatalogItem(Action.SCREEN_ON.name, "Screen On", "Screen"),
        CatalogItem(Action.SCREEN_OFF.name, "Screen Off", "Screen", needsAccessibility = true),
        CatalogItem("ACT_SCREEN_TIMEOUT", "Set Screen Timeout", "Screen", Input.DURATION),
        CatalogItem("ACT_OCR", "Text from Image (OCR)", "Screen"),

        // Variables
        CatalogItem("ACT_ARRAY_MANIP", "Array Manipulation", "Variables"),
        CatalogItem("ACT_CLEAR_DICT", "Clear Dictionary/Array Entry", "Variables"),
        CatalogItem("ACT_CLEAR_VARS", "Clear Variables", "Variables"),
        CatalogItem("ACT_DELETE_VAR", "Delete Variable", "Variables", Input.TEXT),
        CatalogItem("ACT_ENCRYPT_TEXT", "Encrypt/Decrypt Text", "Variables", Input.TEXT),
        CatalogItem(Action.SET_VAR.name, "Set Variable", "Variables", Input.VAR),
        CatalogItem("ACT_TEXT_MANIP", "Text Manipulation", "Variables", Input.TEXT),

        // Volume
        CatalogItem("ACT_DND", "Priority Mode / Do Not Disturb", "Volume"),
        CatalogItem("ACT_SHOW_VOL_POPUP", "Show Volume Popup", "Volume"),
        CatalogItem(Action.SILENT.name, "Silent - Vibrate Off", "Volume"),
        CatalogItem(Action.RING_VIBRATE.name, "Ringer: Vibrate", "Volume"),
        CatalogItem(Action.SOUND.name, "Ringer: Sound", "Volume"),
        CatalogItem("ACT_SPEAKERPHONE", "Speakerphone On/Off", "Volume"),
        CatalogItem("ACT_VIBRATE_TOGGLE", "Vibrate Enable/Disable", "Volume"),
        CatalogItem(Action.MEDIA_VOLUME.name, "Volume Change", "Volume", Input.PERCENT),
        CatalogItem("ACT_VOL_UP_DOWN", "Volume Up/Down", "Volume"),

        // Web Interactions
        CatalogItem("ACT_HTTP_REQ", "HTTP Request", "Web Interactions", Input.TEXT),
        CatalogItem("ACT_HTTP_RESP", "HTTP Server Response", "Web Interactions", Input.TEXT),
        CatalogItem("ACT_JSON_OUT", "JSON Output", "Web Interactions", Input.TEXT),
        CatalogItem("ACT_JSON_PARSE", "JSON Parse", "Web Interactions", Input.TEXT),
        CatalogItem("ACT_UDP", "UDP Command", "Web Interactions", Input.TEXT),
    )

    val constraintCategories: List<String> = listOf(
        "Battery/Power",
        "Connectivity",
        "Date/Time",
        "Device State",
        "Location",
        "Macrox Specific",
        "Media",
        "Notification",
        "Phone",
        "Screen",
        "Sensors",
        "Volume",
    )

    val constraints: List<CatalogItem> = listOf(
        // Battery/Power
        CatalogItem(Condition.BATTERY_BELOW.name, "Battery at or below", "Battery/Power", Input.PERCENT),
        CatalogItem(Condition.BATTERY_ABOVE.name, "Battery at or above", "Battery/Power", Input.PERCENT),
        CatalogItem("CND_BATTERY_SAVER", "Battery Saver State", "Battery/Power"),
        CatalogItem("CND_BATTERY_TEMP", "Battery Temperature", "Battery/Power", Input.PERCENT),
        CatalogItem(Condition.CHARGING.name, "Power Connected (Charging)", "Battery/Power"),
        CatalogItem(Condition.NOT_CHARGING.name, "Power Disconnected", "Battery/Power"),

        // Connectivity
        CatalogItem("CND_BLUETOOTH", "Bluetooth State", "Connectivity"),
        CatalogItem("CND_GPS", "GPS State", "Connectivity"),
        CatalogItem("CND_IP", "IP Address", "Connectivity", Input.TEXT),
        CatalogItem("CND_ROAMING", "In Roaming", "Connectivity"),
        CatalogItem("CND_LOC_MODE", "Location Mode", "Connectivity"),
        CatalogItem("CND_MOBILE_DATA", "Mobile Data On/Off", "Connectivity"),
        CatalogItem("CND_MOBILE_SVC", "Mobile Service Status", "Connectivity"),
        CatalogItem("CND_USB", "USB Device Connection", "Connectivity"),
        CatalogItem("CND_HOTSPOT", "Wifi HotSpot State", "Connectivity"),
        CatalogItem(Condition.ON_WIFI.name, "Wifi State (On WiFi)", "Connectivity"),

        // Date/Time
        CatalogItem("CND_CALENDAR", "Calendar Entry", "Date/Time"),
        CatalogItem("CND_DAY_OF_MONTH", "Day of the Month", "Date/Time"),
        CatalogItem("CND_DAY_OF_WEEK", "Day of the Week", "Date/Time"),
        CatalogItem("CND_MONTH", "Month of the Year", "Date/Time"),
        CatalogItem("CND_STOPWATCH", "Stopwatch", "Date/Time"),
        CatalogItem("CND_SUNRISE_SUNSET", "Sunrise/Sunset", "Date/Time"),
        CatalogItem(Condition.BETWEEN.name, "Time of Day (Between)", "Date/Time", Input.TIME_RANGE),

        // Device State
        CatalogItem("CND_ADB", "ADB Hacked", "Device State"),
        CatalogItem("CND_A11Y_STATE", "Accessibility Service State", "Device State"),
        CatalogItem("CND_AIRPLANE", "Airplane Mode", "Device State"),
        CatalogItem("CND_APP_INSTALLED", "Application Installed", "Device State", Input.APP),
        CatalogItem("CND_APP_RUNNING", "Application Running", "Device State", Input.APP),
        CatalogItem("CND_AUTO_ROTATE", "Auto Rotate", "Device State"),
        CatalogItem("CND_AUTO_SYNC", "Auto Sync", "Device State"),
        CatalogItem("CND_CLIPBOARD", "Clipboard Contents", "Device State", Input.TEXT),
        CatalogItem("CND_DEVICE_LOCK", "Device Locked/Unlocked", "Device State"),
        CatalogItem("CND_NFC", "NFC State", "Device State"),
        CatalogItem("CND_ROAMING_ON", "Roaming Enabled", "Device State"),
        CatalogItem("CND_ROOTED", "Rooted Device", "Device State"),
        CatalogItem("CND_SHIZUKU", "Shizuku State", "Device State"),
        CatalogItem("CND_SPEAKING", "Speaking Text", "Device State"),
        CatalogItem("CND_SYS_SETTING", "System Setting", "Device State", Input.TEXT),
        CatalogItem("CND_BOOT_TIME", "Time Since Boot", "Device State", Input.DURATION),
        CatalogItem("CND_TORCH", "Torch On/Off", "Device State"),
        CatalogItem("CND_USB_TETHER", "USB Tethering State", "Device State"),
        CatalogItem("CND_VPN", "VPN State", "Device State"),

        // Location
        CatalogItem("CND_CELL_TOWER", "Cell Towers", "Location"),
        CatalogItem("CND_GEOFENCE", "Geofence (Location)", "Location"),

        // Macrox Specific
        CatalogItem("CND_LOGIC", "AND / OR / XOR / NOT", "Macrox Specific"),
        CatalogItem("CND_CAT_STATE", "Category Enabled/Disabled", "Macrox Specific"),
        CatalogItem("CND_COMPARE", "Compare Values", "Macrox Specific", Input.TEXT),
        CatalogItem("CND_SCENE", "Custom Scene", "Macrox Specific"),
        CatalogItem("CND_FLOATING_BTN", "Floating Button", "Macrox Specific"),
        CatalogItem("CND_FLOATING_TXT", "Floating Text", "Macrox Specific"),
        CatalogItem("CND_INVOCATION", "Macro Invocation Method", "Macrox Specific"),
        CatalogItem("CND_MACRO_RUNNING", "Macro Running", "Macrox Specific"),
        CatalogItem("CND_MACRO_ENABLED", "Macro(s) Enabled/Disabled", "Macrox Specific"),
        CatalogItem("CND_MACRO_INVOKED", "Macro(s) Invoked/Not Invoked Recently", "Macrox Specific"),
        CatalogItem("CND_DRAWER_STATE", "Macrox Drawer State", "Macrox Specific"),
        CatalogItem("CND_MODE", "Macrox Mode", "Macrox Specific"),
        CatalogItem("CND_VAR", "Macrox Variable", "Macrox Specific", Input.TEXT),
        CatalogItem("CND_TILE_STATE", "Quick Tile State", "Macrox Specific"),
        CatalogItem("CND_TRIGGER_FIRED", "Trigger Fired", "Macrox Specific"),

        // Media
        CatalogItem("CND_HEADPHONE", "Headphone Connection", "Media"),
        CatalogItem("CND_MUSIC_ACTIVE", "Music Active", "Media"),

        // Notification
        CatalogItem("CND_NOTIF_PRESENT", "Notification Present", "Notification", Input.TEXT),
        CatalogItem("CND_NOTIF_VOL", "Notification Volume", "Notification", Input.PERCENT),
        CatalogItem("CND_DND", "Priority Mode / Do Not Disturb", "Notification"),

        // Phone
        CatalogItem("CND_CALL_STATE", "Call State", "Phone"),
        CatalogItem("CND_RINGING", "Phone Ringing", "Phone"),

        // Screen
        CatalogItem("CND_AMBIENT", "Ambient Display State", "Screen"),
        CatalogItem("CND_BRIGHTNESS", "Brightness", "Screen", Input.PERCENT),
        CatalogItem("CND_DARK_THEME", "Dark Theme", "Screen"),
        CatalogItem(Condition.SCREEN_ON.name, "Screen On", "Screen"),
        CatalogItem(Condition.SCREEN_OFF.name, "Screen Off", "Screen"),

        // Sensors
        CatalogItem("CND_FACING", "Device Facing", "Sensors"),
        CatalogItem("CND_ORIENTATION", "Device Orientation", "Sensors"),
        CatalogItem("CND_LIGHT", "Light Sensor", "Sensors", Input.PERCENT),
        CatalogItem("CND_PROXIMITY", "Proximity Sensor", "Sensors"),

        // Volume
        CatalogItem("CND_RINGER_VOL", "Ringer Volume", "Volume", Input.PERCENT),
        CatalogItem("CND_SPEAKER", "Speakerphone On/Off", "Volume"),
        CatalogItem("CND_VOL_LEVEL", "Volume level", "Volume", Input.PERCENT),
    )

    fun triggerTitle(type: String): String =
        triggers.firstOrNull { it.type == type }?.title
            ?: Trigger.values().firstOrNull { it.name == type }?.title
            ?: type

    fun actionTitle(type: String): String =
        actions.firstOrNull { it.type == type }?.title
            ?: Action.values().firstOrNull { it.name == type }?.title
            ?: type

    fun constraintTitle(type: String): String =
        constraints.firstOrNull { it.type == type }?.title
            ?: Condition.values().firstOrNull { it.name == type }?.title
            ?: type
}
