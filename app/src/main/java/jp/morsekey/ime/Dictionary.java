package jp.morsekey.ime;

import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;

final class Dictionary {
  private static KanaConverter instance;

  static synchronized KanaConverter get(AssetManager assets) throws IOException {
    if (instance == null) {
      try (AssetFileDescriptor fd = assets.openFd("kana.mkd");
          FileInputStream input = new FileInputStream(fd.getFileDescriptor())) {
        instance =
            new KanaConverter(
                input
                    .getChannel()
                    .map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getLength()));
      }
    }
    return instance;
  }
}
