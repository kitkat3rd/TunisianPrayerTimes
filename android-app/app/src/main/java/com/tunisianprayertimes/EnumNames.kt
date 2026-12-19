package com.tunisianprayertimes

/**
 * The constant of [E] with this name, as `name` writes it; null for no name or one this build does not know, such as
 * a value that an older or newer build saved or another app put in an intent.
 */
internal inline fun <reified E : Enum<E>> String?.toEnumOrNull(): E? =
    this?.let { name -> enumValues<E>().firstOrNull { it.name == name } }
