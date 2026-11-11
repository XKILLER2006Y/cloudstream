import os
import re

samples = [
    # (issue_id, file_path, lines, expected_symbol_or_keyword)
    ('NAV-01', 'app/src/main/res/layout/fragment_home_head_tv.xml', '48', 'tvtypes_chips'),
    ('NAV-02', 'app/src/main/java/com/lagradost/cloudstream3/ui/home/HomeFragment.kt', '700-720', 'watchHistory'),
    ('MEM-01', 'app/src/main/java/com/lagradost/cloudstream3/utils/BiometricAuthenticator.kt', '28-40', 'biometricPrompt'),
    ('MEM-03', 'app/src/main/java/com/lagradost/cloudstream3/ui/result/ResultViewModel2.kt', '1037-1141', 'AlertDialog'),
    ('UI-01', 'app/src/main/java/com/lagradost/cloudstream3/ui/settings/SettingsPlayer.kt', '337-347', 'delete'),
    ('PLY-02', 'app/src/main/java/com/lagradost/cloudstream3/utils/AppContextUtils.kt', '842-857', 'AUDIOFOCUS'),
    ('PLY-03', 'app/src/main/java/com/lagradost/cloudstream3/ui/player/AbstractPlayerFragment.kt', '118-135', 'player'),
    ('PLY-04', 'app/src/main/java/com/lagradost/cloudstream3/ui/player/PlayerGeneratorViewModel.kt', '299-305', 'loadLinksPrev'),
    ('COR-25', 'app/src/main/java/com/lagradost/cloudstream3/services/DownloadQueueManager.kt', '53-58', 'popQueue'),
    ('COR-26', 'app/src/main/java/com/lagradost/cloudstream3/syncproviders/AuthRepo.kt', '101-105', 'authData'),
    ('COR-27', 'app/src/main/java/com/lagradost/cloudstream3/syncproviders/SyncRepo.kt', '12-30', 'runCatching'),
    ('COR-29', 'app/src/main/java/com/lagradost/cloudstream3/utils/PackageInstaller.kt', '23-47', 'PackageInstaller'),
    ('COR-30', 'app/src/main/java/com/lagradost/cloudstream3/mvvm/ConsistentLiveData.kt', '15-35', 'ConsistentLiveData'),
    ('SEC-18', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainActivity.kt', '30-37', 'insecureApp'),
    ('SEC-19', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/WcoHelper.kt', '38-42', 'raw.githubusercontent.com'),
    ('SEC-20', 'settings.gradle.kts', '15-18', 'mavenLocal'),
    ('SEC-22', 'library/src/androidMain/kotlin/com/lagradost/cloudstream3/utils/WebViewResolver.android.kt', '139-149', 'allowFileAccess'),
    ('NET-01', 'library/src/androidMain/kotlin/com/lagradost/cloudstream3/utils/WebViewResolver.android.kt', '235-244', 'WebResourceResponse'),
    ('NET-02', 'library/src/androidMain/kotlin/com/lagradost/cloudstream3/utils/WebViewResolver.android.kt', '73-78', 'runBlocking'),
    ('NET-03', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/M3u8Helper.kt', '351-353', 'key'),
    ('NET-05', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Gofile.kt', '28-33', 'token'),
    ('PRP-01', 'library/src/jvmMain/kotlin/com/lagradost/cloudstream3/utils/WebViewResolver.jvm.kt', '67-72', 'TODO'),
    ('PRP-02', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/Streamhub.kt', '23', 'Regex'),
    ('PRP-07', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/JsHunter.kt', '67-74', 'c--'),
    ('PRP-10', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/extractors/helper/AesHelper.kt', '108-113', 'hex'),
    ('PRP-14', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/StringUtils.kt', '7-9', 'decodeURLQueryComponent'),
    ('CON-01', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/mvvm/Viewmodel.kt', '176-184', 'mutex.lock'),
    ('CON-02', 'app/src/main/java/com/lagradost/cloudstream3/ui/settings/extensions/ExtensionsViewModel2.kt', '512-520', 'download'),
    ('CON-03', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt', '245', 'supportedTypes'),
    ('CON-08', 'library/src/commonMain/kotlin/com/lagradost/cloudstream3/utils/ImmutableState.kt', '410-420', 'isShown'),
    ('BLD-11', 'app/build.gradle.kts', '120', 'System.currentTimeMillis'),
    ('BLD-12', 'app/build.gradle.kts', '92-94', 'signingConfigs'),
    ('BLD-13', 'gradle.properties', '11', 'in-process')
]

results = []
for issue_id, path, lines, keyword in samples:
    if not os.path.exists(path):
        results.append((issue_id, 'FAIL', f'File {path} NOT FOUND'))
        continue
    with open(path, 'r', encoding='utf-8', errors='ignore') as f:
        content = f.read()
    if keyword.lower() in content.lower():
        results.append((issue_id, 'PASS', f'{path} confirmed containing \"{keyword}\"'))
    else:
        results.append((issue_id, 'FAIL', f'{path} does NOT contain \"{keyword}\"'))

print(f"Sample verification checks: {len(results)}")
for r in results:
    print(f"[{r[1]}] {r[0]}: {r[2]}")
