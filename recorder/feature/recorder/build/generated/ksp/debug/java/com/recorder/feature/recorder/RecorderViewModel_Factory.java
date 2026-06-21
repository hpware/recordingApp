package com.recorder.feature.recorder;

import com.recorder.core.bluetooth.BleConnectionManager;
import com.recorder.core.camera.CameraEngine;
import com.recorder.core.facedetection.FaceDetectorProcessor;
import com.recorder.core.facedetection.FaceTrackingManager;
import com.recorder.core.streaming.StreamManager;
import com.recorder.core.video.FileManager;
import com.recorder.core.video.VideoProcessor;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata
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
public final class RecorderViewModel_Factory implements Factory<RecorderViewModel> {
  private final Provider<CameraEngine> cameraEngineProvider;

  private final Provider<FaceTrackingManager> faceTrackingManagerProvider;

  private final Provider<FaceDetectorProcessor> faceDetectorProcessorProvider;

  private final Provider<FileManager> fileManagerProvider;

  private final Provider<VideoProcessor> videoProcessorProvider;

  private final Provider<StreamManager> streamManagerProvider;

  private final Provider<BleConnectionManager> bleConnectionManagerProvider;

  public RecorderViewModel_Factory(Provider<CameraEngine> cameraEngineProvider,
      Provider<FaceTrackingManager> faceTrackingManagerProvider,
      Provider<FaceDetectorProcessor> faceDetectorProcessorProvider,
      Provider<FileManager> fileManagerProvider, Provider<VideoProcessor> videoProcessorProvider,
      Provider<StreamManager> streamManagerProvider,
      Provider<BleConnectionManager> bleConnectionManagerProvider) {
    this.cameraEngineProvider = cameraEngineProvider;
    this.faceTrackingManagerProvider = faceTrackingManagerProvider;
    this.faceDetectorProcessorProvider = faceDetectorProcessorProvider;
    this.fileManagerProvider = fileManagerProvider;
    this.videoProcessorProvider = videoProcessorProvider;
    this.streamManagerProvider = streamManagerProvider;
    this.bleConnectionManagerProvider = bleConnectionManagerProvider;
  }

  @Override
  public RecorderViewModel get() {
    return newInstance(cameraEngineProvider.get(), faceTrackingManagerProvider.get(), faceDetectorProcessorProvider.get(), fileManagerProvider.get(), videoProcessorProvider.get(), streamManagerProvider.get(), bleConnectionManagerProvider.get());
  }

  public static RecorderViewModel_Factory create(Provider<CameraEngine> cameraEngineProvider,
      Provider<FaceTrackingManager> faceTrackingManagerProvider,
      Provider<FaceDetectorProcessor> faceDetectorProcessorProvider,
      Provider<FileManager> fileManagerProvider, Provider<VideoProcessor> videoProcessorProvider,
      Provider<StreamManager> streamManagerProvider,
      Provider<BleConnectionManager> bleConnectionManagerProvider) {
    return new RecorderViewModel_Factory(cameraEngineProvider, faceTrackingManagerProvider, faceDetectorProcessorProvider, fileManagerProvider, videoProcessorProvider, streamManagerProvider, bleConnectionManagerProvider);
  }

  public static RecorderViewModel newInstance(CameraEngine cameraEngine,
      FaceTrackingManager faceTrackingManager, FaceDetectorProcessor faceDetectorProcessor,
      FileManager fileManager, VideoProcessor videoProcessor, StreamManager streamManager,
      BleConnectionManager bleConnectionManager) {
    return new RecorderViewModel(cameraEngine, faceTrackingManager, faceDetectorProcessor, fileManager, videoProcessor, streamManager, bleConnectionManager);
  }
}
