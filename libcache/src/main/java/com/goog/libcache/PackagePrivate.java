package com.goog.libcache;


import android.annotation.SuppressLint;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import kotlin.RequiresOptIn;

@SuppressLint("ExperimentalAnnotationRetention")
@RequiresOptIn(message = "Only to be used in same package")
@Retention(RetentionPolicy.SOURCE)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface PackagePrivate {}
