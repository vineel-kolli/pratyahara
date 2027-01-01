from pathlib import Path

path = Path("app/src/main/java/org/pratyahara/app/platform/accessibility/AppMonitoringService.kt")
source = path.read_text()

def replace_once(old: str, new: str, label: str) -> None:
    global source
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected exactly one match for {label}; found {count}. No file written.")
    source = source.replace(old, new, 1)

replace_once(
    "    private var lastLaunchedPackage: String? = null\n"
    "    private var suppressedPackage: String? = null\n"
    "    private val lastFeatureCheckAt = mutableMapOf<String, Long>()\n",
    "    private var lastLaunchedPackage: String? = null\n"
    "    private var suppressedPackage: String? = null\n"
    "    private var pendingInstagramBack = false\n"
    "    private val lastFeatureCheckAt = mutableMapOf<String, Long>()\n",
    "Instagram pending state"
)

replace_once(
    "        if (packageName != lastLaunchedPackage) {\n"
    "            lastLaunchedPackage = null\n"
    "        }\n\n"
    "        // Full-app blocking always takes priority.\n",
    "        if (packageName != lastLaunchedPackage) {\n"
    "            lastLaunchedPackage = null\n"
    "        }\n\n"
    "        // Wait until Instagram is foreground again before sending Back.\n"
    "        if (pendingInstagramBack && packageName == INSTAGRAM_PACKAGE) {\n"
    "            pendingInstagramBack = false\n"
    "            val performed = performGlobalAction(GLOBAL_ACTION_BACK)\n"
    "            Log.d(TAG, \"Instagram return-to-home Back action: success=$performed\")\n"
    "            return\n"
    "        }\n\n"
    "        // Full-app blocking always takes priority.\n",
    "Instagram foreground handshake"
)

replace_once(
    "            root.requestFocus()\n"
    "            pauseYoutubePlayback()\n\n"
    "            Log.d(TAG, \"YouTube Shorts accessibility overlay displayed\")\n",
    "            root.requestFocus()\n\n"
    "            Log.d(TAG, \"YouTube Shorts accessibility overlay displayed\")\n"
    "            // Exit the Shorts player after the blocking overlay is visible.\n"
    "            mainHandler.postDelayed({\n"
    "                if (activeService === this && youtubeOverlayVisible) {\n"
    "                    closeYoutubeShorts()\n"
    "                }\n"
    "            }, 350L)\n",
    "automatic YouTube Shorts exit"
)

replace_once(
    "            service.suppressedPackage = packageName\n"
    "            service.lastLaunchedPackage = null\n\n"
    "            Handler(Looper.getMainLooper()).postDelayed({\n"
    "                if (activeService === service &&\n"
    "                    service.suppressedPackage == packageName\n"
    "                ) {\n"
    "                    val performed =\n"
    "                        service.performGlobalAction(GLOBAL_ACTION_BACK)\n\n"
    "                    Log.d(\n"
    "                        TAG,\n"
    "                        \"Back action for $packageName: success=$performed\"\n"
    "                    )\n"
    "                }\n"
    "            }, BACK_ACTION_DELAY_MS)\n",
    "            service.suppressedPackage = packageName\n"
    "            service.lastLaunchedPackage = null\n"
    "            service.pendingInstagramBack = true\n\n"
    "            service.mainHandler.postDelayed({\n"
    "                if (activeService === service && service.pendingInstagramBack) {\n"
    "                    service.pendingInstagramBack = false\n"
    "                    Log.w(TAG, \"Timed out waiting for Instagram to return to foreground\")\n"
    "                }\n"
    "            }, 2_000L)\n",
    "Instagram foreground handshake scheduling"
)

path.write_text(source)
print("Patch applied successfully.")
