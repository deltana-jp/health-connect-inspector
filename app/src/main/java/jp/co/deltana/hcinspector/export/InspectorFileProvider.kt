package jp.co.deltana.hcinspector.export

import androidx.core.content.FileProvider

/** Dedicated subclass, as AndroidX recommends, to avoid conflicts with other libraries and device compatibility issues. */
class InspectorFileProvider : FileProvider()
