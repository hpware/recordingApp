package com.recorder.core.video;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class VideoProcessor_Factory implements Factory<VideoProcessor> {
  private final Provider<FileManager> fileManagerProvider;

  private final Provider<FFmpegSlicer> ffmpegSlicerProvider;

  private final Provider<MetadataWriter> metadataWriterProvider;

  public VideoProcessor_Factory(Provider<FileManager> fileManagerProvider,
      Provider<FFmpegSlicer> ffmpegSlicerProvider,
      Provider<MetadataWriter> metadataWriterProvider) {
    this.fileManagerProvider = fileManagerProvider;
    this.ffmpegSlicerProvider = ffmpegSlicerProvider;
    this.metadataWriterProvider = metadataWriterProvider;
  }

  @Override
  public VideoProcessor get() {
    return newInstance(fileManagerProvider.get(), ffmpegSlicerProvider.get(), metadataWriterProvider.get());
  }

  public static VideoProcessor_Factory create(Provider<FileManager> fileManagerProvider,
      Provider<FFmpegSlicer> ffmpegSlicerProvider,
      Provider<MetadataWriter> metadataWriterProvider) {
    return new VideoProcessor_Factory(fileManagerProvider, ffmpegSlicerProvider, metadataWriterProvider);
  }

  public static VideoProcessor newInstance(FileManager fileManager, FFmpegSlicer ffmpegSlicer,
      MetadataWriter metadataWriter) {
    return new VideoProcessor(fileManager, ffmpegSlicer, metadataWriter);
  }
}
