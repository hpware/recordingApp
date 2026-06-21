package com.recorder.core.facedetection;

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
public final class AutoSliceMarker_Factory implements Factory<AutoSliceMarker> {
  @Override
  public AutoSliceMarker get() {
    return newInstance();
  }

  public static AutoSliceMarker_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static AutoSliceMarker newInstance() {
    return new AutoSliceMarker();
  }

  private static final class InstanceHolder {
    private static final AutoSliceMarker_Factory INSTANCE = new AutoSliceMarker_Factory();
  }
}
