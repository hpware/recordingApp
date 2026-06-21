package com.recorder.core.video;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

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
public final class FFmpegSlicer_Factory implements Factory<FFmpegSlicer> {
  @Override
  public FFmpegSlicer get() {
    return newInstance();
  }

  public static FFmpegSlicer_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static FFmpegSlicer newInstance() {
    return new FFmpegSlicer();
  }

  private static final class InstanceHolder {
    private static final FFmpegSlicer_Factory INSTANCE = new FFmpegSlicer_Factory();
  }
}
