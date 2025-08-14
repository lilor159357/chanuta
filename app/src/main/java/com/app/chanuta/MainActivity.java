    package com.app.chanuta;

    import android.app.Activity;
    import android.app.DownloadManager;
    import android.app.NotificationChannel;
    import android.app.NotificationManager;
    import android.app.PendingIntent;
    import android.content.BroadcastReceiver;
    import android.content.Context;
    import android.content.Intent;
    import android.content.IntentFilter;
    import android.content.pm.PackageInfo;
    import android.content.pm.PackageManager;
    import android.database.Cursor;
    import android.graphics.Bitmap;
    import android.graphics.BitmapFactory;
    import android.net.Uri;
    import android.os.Build;
    import android.os.Bundle;
    import android.os.Environment;
    import android.util.Log;
    import android.view.KeyEvent;
    import android.view.View;
    import android.view.WindowManager;
    import android.webkit.URLUtil;
    import android.webkit.WebChromeClient;
    import android.webkit.WebResourceRequest;
    import android.webkit.WebSettings;
    import android.webkit.WebView;
    import android.webkit.WebViewClient;
    import android.widget.FrameLayout;
    import android.widget.ImageView;
    import android.widget.Toast;

    import androidx.activity.EdgeToEdge;
    import androidx.appcompat.app.AppCompatActivity;
    import androidx.appcompat.app.AppCompatDelegate;
    import androidx.core.app.NotificationCompat;
    import androidx.core.content.FileProvider;
    import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

    import java.io.BufferedOutputStream;
    import java.io.BufferedReader;
    import java.io.File;
    import java.io.FileInputStream;
    import java.io.FileOutputStream;
    import java.io.FileReader;
    import java.io.IOException;
    import java.io.InputStream;
    import java.io.InputStreamReader;
    import java.util.Arrays;
    import java.util.List;
    import java.util.zip.ZipEntry;
    import java.util.zip.ZipInputStream;

    import im.delight.android.webview.AdvancedWebView;

    public class MainActivity extends AppCompatActivity {

        private AdvancedWebView webView;
        private SwipeRefreshLayout swipeRefreshLayout;
        private ImageView imageLoading1, imageLoading2;
        private boolean isFirstLoad = true;
        private static final String ZIP_FILE_NAME = "chanutaplay.zip";
        private static final String SCRIPT_FILE_NAME = "install_script.txt";
        private static final String APK_FILE_NAME = "chanutaplay.apk";
        private boolean isScriptExecuted = false;
        private long downloadId;  // Store the download ID for verification
        private boolean isDownloadInProgress = false;  // New flag to track ongoing download





        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            EdgeToEdge.enable(this);
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            setContentView(R.layout.activity_main);
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);

            swipeRefreshLayout = findViewById(R.id.swipeContainer);
            swipeRefreshLayout.setEnabled(false);
            webView = findViewById(R.id.webView);
            imageLoading1 = findViewById(R.id.imageLoading1);
            imageLoading2 = findViewById(R.id.imageLoading2);

            // Show loading images at the start
            showLoadingImages();

            // Set up swipe-to-refresh functionality
            swipeRefreshLayout.setOnRefreshListener(() -> webView.reload());

            webView.setWebChromeClient(new MyChrome());
            webView.setWebViewClient(new costumwebviewclient(this) {
                @Override
                public void onPageFinished(WebView view, String url) {
                    if (isFirstLoad) {
                        hideLoadingImages();
                        isFirstLoad = false;
                        swipeRefreshLayout.setEnabled(true);
                    }
                    swipeRefreshLayout.setRefreshing(false);
                    webView.setVisibility(View.VISIBLE);
                }
            });

            // WebView settings
            WebSettings settings = webView.getSettings();
            settings.setBuiltInZoomControls(true);
            settings.setDisplayZoomControls(false);
            settings.setLoadWithOverviewMode(true);
            settings.setUseWideViewPort(true);
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            }

            // Load initial URL
            Intent intent = getIntent();
            Uri data = intent.getData();
            if (data != null) {
                webView.loadUrl(data.toString());
            } else {
                webView.loadUrl(getResources().getString(R.string.urlforloadig));
            }

            // Set up download listener
            webView.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) -> {
                if (isDownloadInProgress) {
                    Toast.makeText(this, "ההורדה כבר בתהליך", Toast.LENGTH_SHORT).show();
                    return;
                }

                String originalFileName = URLUtil.guessFileName(url, contentDisposition, mimetype);
                File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File downloadedFile = new File(downloadsDir, originalFileName);

                // Define paths for ZIP and extracted folder
                File zipFile = new File(downloadsDir, "chanutaplay.zip");
                File extractFolder = new File(downloadsDir, "extracted");

                // Delete existing ZIP file and extracted folder before proceeding
                if (zipFile.exists() && zipFile.delete()) {
                    Log.d("Download", "Existing ZIP file deleted.");
                }
                if (extractFolder.exists()) {
                    deleteFolderRecursively(extractFolder);
                    Log.d("Download", "Existing extracted folder deleted.");
                }

                // Create the download request with the original file name
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                request.setTitle(originalFileName);
                request.setDescription("מוריד קובץ...");
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                request.setDestinationUri(Uri.fromFile(downloadedFile));

                DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                downloadId = dm.enqueue(request);
                isDownloadInProgress = true;  // Set the flag to true when download starts
                Toast.makeText(getApplicationContext(), "מוריד...", Toast.LENGTH_SHORT).show();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    registerReceiver(onComplete, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED);
                }else{
                    registerReceiver(onComplete, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
                }
            });



        }

        private final BroadcastReceiver onComplete = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);

                if (id != downloadId) {
                    return; // Ignore other downloads
                }
                // Reset the download in progress flag as the download is now complete
                isDownloadInProgress = false;

                // Define paths for ZIP and extracted folder
                File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File zipFile = new File(downloadsDir, "chanutaplay.zip");
                File extractFolder = new File(downloadsDir, "extracted");
                if (isDeviceRooted()) {
                    String rootWarning = "Root detected: Extraction and installation may not proceed as expected due to security policies.";
                    Log.e("RootDetection", rootWarning);

                }
                if (extractFolder.exists()) {
                    deleteFolderRecursively(extractFolder);
                    Log.d("Download", "Existing extracted folder deleted.");
                }


                Toast.makeText(getApplicationContext(), "הורדה הושלמה", Toast.LENGTH_SHORT).show();

                DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                DownloadManager.Query query = new DownloadManager.Query();
                query.setFilterById(downloadId);
                Cursor cursor = dm.query(query);

                if (cursor != null && cursor.moveToFirst()) {
                    String filePath = null;

                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        int columnIndex = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_FILENAME);
                        if (columnIndex != -1) {
                            filePath = cursor.getString(columnIndex);
                        }
                    } else {
                        int columnIndex = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
                        if (columnIndex != -1) {
                            String uriString = cursor.getString(columnIndex);
                            if (uriString != null) {
                                Uri uri = Uri.parse(uriString);
                                filePath = uri.getPath();
                            }
                        }
                    }

                    if (filePath != null) {
                        File downloadedFile = new File(filePath);

                        // Only proceed with unzip and execution if the file name matches "chanutaplay.zip"
                        if ("chanutaplay.zip".equals(downloadedFile.getName()) && downloadedFile.exists()) {
                            handleDownloadedZip(filePath);
                        }
                    }
                    cursor.close();
                }
                if (zipFile.exists()) {
                    extractApkFile(zipFile, downloadsDir);
                } else {
                    Log.e("DownloadComplete", "ZIP file not found after download completion.");
                }

                unregisterReceiver(this);
            }
        };

        private boolean isDeviceRooted() {
            String[] paths = {
                    "/system/app/Superuser.apk", "/sbin/su", "/system/bin/su",
                    "/system/xbin/su", "/data/local/xbin/su", "/data/local/bin/su",
                    "/system/sd/xbin/su", "/system/bin/failsafe/su", "/data/local/su"
            };
            for (String path : paths) {
                if (new File(path).exists()) {
                    Log.d("RootCheck", "Device rooted: Found superuser file at " + path);
                    return true;
                }
            }
            Log.d("RootCheck", "Device not rooted: No superuser files detected.");
            return false;
        }

        private void extractApkFile(File zipFile, File destinationDir) {
            Log.d("Extract", "extractApkFile() called");

            if (!destinationDir.exists() && !destinationDir.mkdirs()) {
                Log.e("Extract", "Failed to create destination directory.");
                Toast.makeText(this, "Failed to create directory for extraction.", Toast.LENGTH_SHORT).show();
                return;
            }

            File apkFile = null;
            String appName = "Default App Name"; // Default app name if app_name.txt is missing
            File iconFile = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "icon.png"); // Change icon destination to Downloads

            try (ZipInputStream zis = new ZipInputStream(getContentResolver().openInputStream(Uri.fromFile(zipFile)))) {
                ZipEntry zipEntry;
                while ((zipEntry = zis.getNextEntry()) != null) {

                    // Extract APK file
                    if (zipEntry.getName().endsWith(".apk")) {
                        apkFile = new File(destinationDir, "extracted_apk_name.apk");

                        // Delete any existing file to avoid conflicts
                        if (apkFile.exists() && !apkFile.delete()) {
                            Log.e("Extract", "Failed to delete existing APK file.");
                            Toast.makeText(this, "Failed to overwrite existing APK.", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        // Extract APK file
                        try (FileOutputStream fos = new FileOutputStream(apkFile)) {
                            byte[] buffer = new byte[1024];
                            int length;
                            while ((length = zis.read(buffer)) > 0) {
                                fos.write(buffer, 0, length);
                            }
                        }
                        Log.d("Extract", "APK file extracted successfully: " + apkFile.getAbsolutePath());
                    }

                    // Extract app_name.txt file and read app name
                    else if (zipEntry.getName().endsWith("app_name.txt")) {
                        File appNameFile = new File(destinationDir, "app_name.txt");

                        // Extract app_name.txt file
                        try (FileOutputStream fos = new FileOutputStream(appNameFile)) {
                            byte[] buffer = new byte[1024];
                            int length;
                            while ((length = zis.read(buffer)) > 0) {
                                fos.write(buffer, 0, length);
                            }
                        }

                        // Read the app name from app_name.txt
                        try (BufferedReader br = new BufferedReader(new FileReader(appNameFile))) {
                            appName = br.readLine(); // Read the first line as the app name
                            Log.d("Extract", "App name extracted: " + appName);
                        } catch (IOException e) {
                            Log.e("Extract", "Failed to read app_name.txt: " + e.getMessage());
                        } finally {
                            // Delete app_name.txt after reading if needed
                            if (appNameFile.delete()) {
                                Log.d("Extract", "app_name.txt deleted successfully.");
                            } else {
                                Log.e("Extract", "Failed to delete app_name.txt.");
                            }
                        }
                    }

                    // Extract icon.png file to Downloads folder
                    else if (zipEntry.getName().endsWith("icon.png")) {
                        // Delete existing icon file if needed
                        if (iconFile.exists() && !iconFile.delete()) {
                            Log.e("Extract", "Failed to delete existing icon.png.");
                        }

                        // Extract icon.png
                        try (FileOutputStream fos = new FileOutputStream(iconFile)) {
                            byte[] buffer = new byte[1024];
                            int length;
                            while ((length = zis.read(buffer)) > 0) {
                                fos.write(buffer, 0, length);
                            }
                        }
                        Log.d("Extract", "icon.png extracted successfully: " + iconFile.getAbsolutePath());
                    }

                    zis.closeEntry();
                }

                // Check if APK file was found and extracted
                if (apkFile != null) {
                    // Delete the ZIP file after successful extraction
                    if (zipFile.delete()) {
                        Log.d("Extract", "ZIP file deleted successfully after extraction.");
                    } else {
                        Log.e("Extract", "Failed to delete ZIP file after extraction.");
                    }
                    showDownloadNotification(apkFile.getAbsolutePath(), appName, iconFile); // Pass apkFile path, appName, and iconFile to notification
                } else {
                    Toast.makeText(this, "No APK file found in ZIP.", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Log.e("Extract", "Error extracting files: " + e.getMessage());
                Toast.makeText(this, "Extraction failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }

        private void showDownloadNotification(String apkFilePath, String appName, File iconFile) {
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            String channelId = "download_channel";

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(channelId, "Download Notifications", NotificationManager.IMPORTANCE_HIGH);
                notificationManager.createNotificationChannel(channel);
            }

            Bitmap appIcon = null;
            if (iconFile.exists()) {
                appIcon = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
            }
            if (appIcon == null) {
                appIcon = BitmapFactory.decodeResource(getResources(), R.drawable.icon); // Fallback icon
            }

            // Generate content URI with FileProvider
            Uri apkUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", new File(apkFilePath));

            Intent installIntent = new Intent(Intent.ACTION_VIEW);
            installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            installIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);

            PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, installIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                    .setSmallIcon(R.drawable.ic_stat_name)
                    .setContentTitle("הורדת " + appName + " הושלמה.")
                    .setContentText("לחץ כאן להתקנת " + appName + ".")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setLargeIcon(appIcon)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true);

            notificationManager.notify(1, builder.build());

            if (iconFile.exists()) {
                if (iconFile.delete()) {
                    Log.d("Notification", "icon.png deleted successfully after notification.");
                } else {
                    Log.e("Notification", "Failed to delete icon.png after notification.");
                }
            }
        }


        // Helper method to read app name from file and delete it after

        private void handleDownloadedZip(String zipFilePath) {
            Log.d("ZipHandler", "Starting to handle zip file at: " + zipFilePath);

            try {
                File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File extractFolder = new File(downloadsDir, "extracted");

                // Ensure extraction folder is clean
                if (extractFolder.exists()) {
                    Log.d("ZipHandler", "Deleting existing extracted folder.");
                    deleteFolderRecursively(extractFolder);
                }

                extractFolder.mkdirs();
                Log.d("ZipHandler", "Extract folder created: " + extractFolder.getAbsolutePath());

                extractZipFile(zipFilePath, extractFolder);

                File scriptFile = new File(extractFolder, "chanutaplay/install_script.txt");
                if (scriptFile.exists()) {
                    String scriptCommands = readScriptFromFile(scriptFile);
                    executeScript(scriptCommands);
                } else {
                    Log.e("ZipHandler", "Script file not found in extracted folder.");
                }

            } catch (Exception e) {
                e.printStackTrace();
                Log.e("ZipHandler", "Failed to handle zip file: " + e.getMessage());
            }
        }


        // Helper method to delete a folder and its contents
        private void deleteFolderRecursively(File folder) {
            if (folder.isDirectory()) {
                for (File child : folder.listFiles()) {
                    deleteFolderRecursively(child);
                }
            }
            folder.delete(); // Delete the file or empty directory
        }

        @Override
        protected void onDestroy() {
            super.onDestroy();
            unregisterReceiver(onComplete); // Unregister the broadcast receiver
        }



        private void extractZipFile(String zipFilePath, File targetFolder) {
            try (ZipInputStream zipInputStream = new ZipInputStream(new FileInputStream(zipFilePath))) {
                ZipEntry zipEntry;
                while ((zipEntry = zipInputStream.getNextEntry()) != null) {
                    File outputFile = new File(targetFolder, zipEntry.getName());

                    Log.d("ZipExtraction", "Extracting entry: " + zipEntry.getName());

                    if (zipEntry.isDirectory()) {
                        if (outputFile.mkdirs() || outputFile.isDirectory()) {
                            Log.d("ZipExtraction", "Directory created: " + outputFile.getAbsolutePath());
                        }
                    } else {
                        File parentDir = outputFile.getParentFile();
                        if (!parentDir.exists() && parentDir.mkdirs()) {
                            Log.d("ZipExtraction", "Parent directory created: " + parentDir.getAbsolutePath());
                        }

                        // Rename if file exists
                        if (outputFile.exists()) {
                            Log.d("ZipExtraction", "File already exists: " + outputFile.getAbsolutePath() + ", skipping extraction.");
                        } else {
                            try {
                                copyStreamToFile(zipInputStream, outputFile);
                                Log.d("ZipExtraction", "File extracted: " + outputFile.getAbsolutePath());
                            } catch (Exception e) {
                                Log.e("ZipExtraction", "Failed to write file: " + outputFile.getAbsolutePath(), e);
                            }
                        }
                    }
                    zipInputStream.closeEntry();
                }
            } catch (IOException e) {
                Log.e("ZipExtraction", "Extraction failed", e);
                Toast.makeText(this, "Extraction failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }



        private void copyStreamToFile(InputStream inputStream, File outputFile) throws Exception {
            int fileCounter = 1;
            String originalFileName = outputFile.getName();
            String fileExtension = "";

            int extensionIndex = originalFileName.lastIndexOf(".");
            if (extensionIndex > 0) {
                fileExtension = originalFileName.substring(extensionIndex);
                originalFileName = originalFileName.substring(0, extensionIndex);
            }

            while (outputFile.exists()) {
                outputFile = new File(outputFile.getParent(), originalFileName + "_" + fileCounter + fileExtension);
                fileCounter++;

                // Check for a runaway counter to prevent infinite loop
                if (fileCounter > 1000) { // Adjust threshold based on typical requirements
                    throw new IOException("Exceeded maximum renaming attempts for " + outputFile.getAbsolutePath());
                }
            }

            try (BufferedOutputStream outputStream = new BufferedOutputStream(new FileOutputStream(outputFile))) {
                byte[] buffer = new byte[1024];
                int length;
                while ((length = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, length);
                }
                outputStream.flush();
            }
        }


        private String readScriptFromFile(File scriptFile) {
            StringBuilder scriptContent = new StringBuilder();
            if (scriptFile.exists()) {
                try (BufferedReader br = new BufferedReader(new FileReader(scriptFile))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        scriptContent.append(line).append("\n");
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                    return null; // or handle the error as needed
                }
            } else {
                Toast.makeText(this, "Script file not found: " + scriptFile.getAbsolutePath(), Toast.LENGTH_LONG).show();
            }
            return scriptContent.toString();
        }

        private void executeScript(String scriptCommands) {
            // Check if device is rooted before attempting to execute the script
            if (!isDeviceRooted()) {
                Log.d("ScriptExecution", "Device not rooted. Skipping script execution.");

                // Show installation notification even if the device is not rooted

                return;
            }

            Toast.makeText(this, "מתקין...", Toast.LENGTH_LONG).show();
            if (isScriptExecuted) {
                Log.d("ScriptExecution", "Script already executed, skipping.");
                return;
            }

            try {
                File tempScriptFile = new File(getCacheDir(), "temp_script.sh");
                try (FileOutputStream fos = new FileOutputStream(tempScriptFile)) {
                    fos.write(scriptCommands.getBytes());
                }

                Process process = Runtime.getRuntime().exec(new String[]{"sh", tempScriptFile.getAbsolutePath()});

                BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
                BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()));

                StringBuilder output = new StringBuilder();
                StringBuilder errors = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
                while ((line = errorReader.readLine()) != null) {
                    errors.append(line).append("\n");
                }

                int exitCode = process.waitFor();
                if (exitCode == 0) {
                    Toast.makeText(this, "האפליקציה הותקנה בהצלחה!", Toast.LENGTH_LONG).show();
                    showInstallationNotification(); // Show custom notification
                } else {
                    Log.e("ScriptExecution", "Script failed with errors: " + errors.toString());
                    Toast.makeText(this, "Script execution failed with exit code " + exitCode + ": " + errors.toString(), Toast.LENGTH_LONG).show();
                }
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(this, "Error executing script: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }


        private void showInstallationNotification() {
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            String channelId = "installation_channel";

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(channelId, "Installation Notifications", NotificationManager.IMPORTANCE_HIGH);
                notificationManager.createNotificationChannel(channel);
            }

            // Set default app name and icon
            String appName = "האפליקציה";
            Bitmap appIcon = BitmapFactory.decodeResource(getResources(), R.drawable.icon);  // Default icon

            // Paths for extracted files
            File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File appNameFile = new File(downloadsDir, "app_name.txt");
            File iconFile = new File(downloadsDir, "icon.png");

            // Read app name
            if (appNameFile.exists()) {
                try (BufferedReader br = new BufferedReader(new FileReader(appNameFile))) {
                    appName = br.readLine();
                    Log.d("Notification", "App name loaded: " + appName);
                } catch (IOException e) {
                    Log.e("Notification", "Failed to read app_name.txt", e);
                } finally {
                    if (appNameFile.delete()) {
                        Log.d("Notification", "app_name.txt deleted successfully.");
                    } else {
                        Log.e("Notification", "Failed to delete app_name.txt.");
                    }
                }
            } else {
                Log.e("Notification", "app_name.txt not found.");
            }

            // Load icon from icon.png
            if (iconFile.exists()) {
                Log.d("Notification", "icon.png found, attempting to load.");
                appIcon = BitmapFactory.decodeFile(iconFile.getAbsolutePath());

                if (appIcon == null) {
                    Log.e("Notification", "Failed to decode icon.png, using fallback.");
                    appIcon = BitmapFactory.decodeResource(getResources(), R.drawable.icon);
                } else {
                    Log.d("Notification", "icon.png successfully loaded.");
                }
            } else {
                Log.e("Notification", "icon.png not found, using fallback icon.");
            }

            PendingIntent pendingIntent = null;
            String lastInstalledPackage = getLastInstalledOrUpdatedPackage();
            if (lastInstalledPackage != null) {
                Intent launchIntent = getPackageManager().getLaunchIntentForPackage(lastInstalledPackage);
                if (launchIntent != null) {
                    pendingIntent = PendingIntent.getActivity(this, 0, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                }
            }

            NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                    .setSmallIcon(R.drawable.ic_stat_name)
                    .setContentTitle("האפליקציה " + appName + " הותקנה בהצלחה!")
                    .setContentText("לחץ כאן לפתיחת " + appName + ".")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setLargeIcon(appIcon)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true);

            notificationManager.notify(1001, builder.build());

            // Delete icon.png after showing the notification
            if (iconFile.exists()) {
                if (iconFile.delete()) {
                    Log.d("Notification", "icon.png deleted successfully after notification.");
                } else {
                    Log.e("Notification", "Failed to delete icon.png after notification.");
                }
            }
        }



        private String getLastInstalledOrUpdatedPackage() {
            PackageManager packageManager = getPackageManager();
            List<PackageInfo> packages = packageManager.getInstalledPackages(0);
            String latestPackage = null;
            long latestTimestamp = 0;

            for (PackageInfo pkgInfo : packages) {
                // Get the most recent timestamp, considering both installation and update times
                long installedOrUpdatedTime = Math.max(pkgInfo.firstInstallTime, pkgInfo.lastUpdateTime);

                if (installedOrUpdatedTime > latestTimestamp) {
                    latestTimestamp = installedOrUpdatedTime;
                    latestPackage = pkgInfo.packageName;
                }
            }

            return latestPackage;
        }





        private void showLoadingImages() {
            imageLoading1.setVisibility(View.VISIBLE);
            imageLoading2.setVisibility(View.VISIBLE);
            webView.setVisibility(View.GONE);
        }

        private void hideLoadingImages() {
            imageLoading1.setVisibility(View.GONE);
            imageLoading2.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
        }

        @Override
        public boolean onKeyDown(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_BACK && this.webView.canGoBack()) {
                this.webView.goBack();
                return true;
            }
            return super.onKeyDown(keyCode, event);
        }

        private class MyChrome extends WebChromeClient {
            View fullscreen;

            @Override
            public void onHideCustomView() {
                fullscreen.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                webView.setVisibility(View.GONE);
                if (fullscreen != null) {
                    ((FrameLayout) getWindow().getDecorView()).removeView(fullscreen);
                }
                fullscreen = view;
                ((FrameLayout) getWindow().getDecorView()).addView(fullscreen, new FrameLayout.LayoutParams(-1, -1));
                fullscreen.setVisibility(View.VISIBLE);
            }
        }
    }

    class costumwebviewclient extends WebViewClient {
        private Activity activity;

        public costumwebviewclient(Activity activity) {
            this.activity = activity;
        }

        // API level less than 24
        public boolean shouldOverrideUrlLoading(WebView webView, String url){
            List<String> allowedHosts = Arrays.asList(costumwebviewclient.this.activity.getResources().getStringArray(R.array.allowurl));
            String host = Uri.parse(url).getHost();
            if (allowedHosts.contains(host)) {
                return false;
            }


            // Reject everything else.
            return true;
        }

        // API level >= 24
        @Override
        public boolean shouldOverrideUrlLoading(WebView webView, WebResourceRequest request){
            List<String> allowedHosts = Arrays.asList(costumwebviewclient.this.activity.getResources().getStringArray(R.array.allowurl));
            String host = Uri.parse(request.getUrl().toString()).getHost();
            if (allowedHosts.contains(host)) {
                return false;
            }


            // Reject everything else.
            return true;
        }
    }