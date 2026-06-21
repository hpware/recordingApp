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
public final class FaceTrackingManager_Factory implements Factory<FaceTrackingManager> {
  @Override
  public FaceTrackingManager get() {
    return newInstance();
  }

  public static FaceTrackingManager_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static FaceTrackingManager newInstance() {
    return new FaceTrackingManager();
  }

  private static final class InstanceHolder {
    private static final FaceTrackingManager_Factory INSTANCE = new FaceTrackingManager_Factory();
  }
}
