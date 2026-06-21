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
public final class FrameEncoder_Factory implements Factory<FrameEncoder> {
  @Override
  public FrameEncoder get() {
    return newInstance();
  }

  public static FrameEncoder_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static FrameEncoder newInstance() {
    return new FrameEncoder();
  }

  private static final class InstanceHolder {
    private static final FrameEncoder_Factory INSTANCE = new FrameEncoder_Factory();
  }
}
