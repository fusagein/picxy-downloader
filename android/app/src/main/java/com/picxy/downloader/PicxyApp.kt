package com.picxy.downloader

import android.app.Application

/**
 * The engine (Python + yt-dlp + ffmpeg) is initialised off the main thread by
 * MainViewModel, so the Application class stays intentionally thin.
 */
class PicxyApp : Application()
