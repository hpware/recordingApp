package com.recorder.core.streaming;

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
public final class StreamManager_Factory implements Factory<StreamManager> {
  private final Provider<MjpegServer> mjpegServerProvider;

  private final Provider<FrameEncoder> frameEncoderProvider;

  private final Provider<LocalServerManager> localServerManagerProvider;

  public StreamManager_Factory(Provider<MjpegServer> mjpegServerProvider,
      Provider<FrameEncoder> frameEncoderProvider,
      Provider<LocalServerManager> localServerManagerProvider) {
    this.mjpegServerProvider = mjpegServerProvider;
    this.frameEncoderProvider = frameEncoderProvider;
    this.localServerManagerProvider = localServerManagerProvider;
  }

  @Override
  public StreamManager get() {
    return newInstance(mjpegServerProvider.get(), frameEncoderProvider.get(), localServerManagerProvider.get());
  }

  public static StreamManager_Factory create(Provider<MjpegServer> mjpegServerProvider,
      Provider<FrameEncoder> frameEncoderProvider,
      Provider<LocalServerManager> localServerManagerProvider) {
    return new StreamManager_Factory(mjpegServerProvider, frameEncoderProvider, localServerManagerProvider);
  }

  public static StreamManager newInstance(MjpegServer mjpegServer, FrameEncoder frameEncoder,
      LocalServerManager localServerManager) {
    return new StreamManager(mjpegServer, frameEncoder, localServerManager);
  }
}
