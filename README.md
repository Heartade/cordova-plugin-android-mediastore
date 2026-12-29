# cordova-plugin-android-mediastore
This Cordova plugin decodes a base64 image, saves it as PNG, JPEG, or WebP, and adds it to the Android gallery.

Useful when capturing an HTML canvas.

## Android setup

For Android 16 (API 36), use Cordova Android 15.1 in your app with JDK 17,
Android SDK Platform 36, and Android SDK Build Tools 36.0.0.

```sh
cordova platform add android@15.1.0
```

The plugin declares Cordova Android 10 or later. The app's installed platform
sets its minimum and target Android versions. On Android 10 and later, saving
images through MediaStore requires no storage permission. On Android 9 and
earlier, the host app must obtain `WRITE_EXTERNAL_STORAGE` before calling `store`.

## API

`store(byteString, fileDir, fileName, success, error)` selects the output format
from the filename extension. Use `.png` for PNG, `.jpg` or `.jpeg` for JPEG,
or `.webp` for WebP. Extensions are case-insensitive. Missing and unrecognized
extensions retain the legacy PNG output. The input can be any image format that
Android's bitmap decoder supports. JPEG encoding does not preserve transparency.

```javascript
//CordovaAndroidMediaStore.js

/**
 * @param byteString the bytestring part of the base64 dataURI (excludes the MIME part, see the example)
 * @param fileDir the relative directory to save the file to.
 * @param fileName the output filename, including the desired extension
 */
exports.store = function (byteString, fileDir, fileName, success, error) {
    exec(success, error, 
        'CordovaAndroidMediaStore', 
        'store', 
        [byteString, fileDir, fileName]);
};
```

## example
```typescript
let dataURItoGallery: (dataURI: string) => Blob = (dataURI) => {
    // Get bytestring part of the image dataURI
    let byteString = dataURI.split(",")[1];
    cordova.plugins.CordovaAndroidMediaStore.store(byteString, "Pictures", `${Date.now()}.png`);
};
```
