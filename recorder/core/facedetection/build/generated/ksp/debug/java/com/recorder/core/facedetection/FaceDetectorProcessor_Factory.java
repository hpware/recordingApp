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
public final class FaceDetectorProcessor_Factory implements Factory<FaceDetectorProcessor> {
  @Override
  public FaceDetectorProcessor get() {
    return newInstance();
  }

  public static FaceDetectorProcessor_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static FaceDetectorProcessor newInstance() {
    return new FaceDetectorProcessor();
  }

  private static final class InstanceHolder {
    private static final FaceDetectorProcessor_Factory INSTANCE = new FaceDetectorProcessor_Factory();
  }
}
