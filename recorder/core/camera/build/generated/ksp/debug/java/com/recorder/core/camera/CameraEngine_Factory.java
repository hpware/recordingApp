package com.recorder.core.camera;

import android.content.Context;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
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
public final class CameraEngine_Factory implements Factory<CameraEngine> {
  private final Provider<Context> contextProvider;

  public CameraEngine_Factory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public CameraEngine get() {
    return newInstance(contextProvider.get());
  }

  public static CameraEngine_Factory create(Provider<Context> contextProvider) {
    return new CameraEngine_Factory(contextProvider);
  }

  public static CameraEngine newInstance(Context context) {
    return new CameraEngine(context);
  }
}
