# runner.py calls Downloader.write() by name through Chaquopy, so R8 must not rename or drop it
-keep class dev.ayazmirza.gdl.Downloader { public *; }
-keep class com.chaquo.python.** { *; }
