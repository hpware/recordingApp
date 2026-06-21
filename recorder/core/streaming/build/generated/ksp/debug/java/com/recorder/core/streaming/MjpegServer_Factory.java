package com.recorder.core.streaming;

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
public final class MjpegServer_Factory implements Factory<MjpegServer> {
  @Override
  public MjpegServer get() {
    return newInstance();
  }

  public static MjpegServer_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static MjpegServer newInstance() {
    return new MjpegServer();
  }

  private static final class InstanceHolder {
    private static final MjpegServer_Factory INSTANCE = new MjpegServer_Factory();
  }
}
