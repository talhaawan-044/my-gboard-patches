package dev.mygboard.patches

import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val DEFAULT_RENAMED_PACKAGE = "com.mygboard.inputmethod.latin"
private const val DEFAULT_DISPLAY_NAME = "My Gboard"
private val PACKAGE_NAME_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
private val SETTINGS_XML_FILES = listOf(
    "res/xml/settings.xml",
    "res/xml/settings_legacy.xml",
)

/**
 * Renames Gboard's package, provider authorities, custom permissions, and app label so
 * "My Gboard" installs cleanly side-by-side alongside preinstalled system Gboard.
 */
@Suppress("unused")
val myGboardPackageRenamePatch = patch(
    name = "Package Rename",
    description = "Renames Gboard to \"My Gboard\" with a separate package name so it installs side-by-side with system Gboard without root. Both the app name and package name are customizable.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_GBOARD)

    val packageNameOption = stringOption(
        key = "package_name",
        default = DEFAULT_RENAMED_PACKAGE,
        title = "Package name",
        description = "Custom package name for side-by-side installation. Set to com.google.android.inputmethod.latin to keep the original package.",
    )

    val displayNameOption = stringOption(
        key = "app_display_name",
        default = DEFAULT_DISPLAY_NAME,
        title = "App display name",
        description = "Name shown in your Android keyboard picker and app drawer.",
    )

    execute {
        val targetPackage = packageNameOption.value?.trim().orEmpty()
        require(PACKAGE_NAME_REGEX.matches(targetPackage) && targetPackage.length <= 255) {
            "Invalid package name: '$targetPackage'"
        }
        val displayName = displayNameOption.value?.trim().orEmpty()

        document("AndroidManifest.xml").use { manifestDoc ->
            val manifest = manifestDoc.documentElement
            val currentPackage = manifest.getAttribute("package")

            if (displayName.isNotEmpty()) {
                val app = manifest.directChildElements("application").firstOrNull()
                    ?: error("Missing <application> in AndroidManifest.xml")
                app.setAndroidAttr("label", displayName)
            }

            if (targetPackage == Constants.GBOARD_PACKAGE_NAME || currentPackage != Constants.GBOARD_PACKAGE_NAME) {
                return@use
            }

            rewriteManifestPackage(manifestDoc, Constants.GBOARD_PACKAGE_NAME, targetPackage)
        }

        if (targetPackage != Constants.GBOARD_PACKAGE_NAME) {
            SETTINGS_XML_FILES.forEach { xmlPath ->
                try {
                    document(xmlPath).use { settingsDoc ->
                        rewriteSettingsTargetPackage(settingsDoc, Constants.GBOARD_PACKAGE_NAME, targetPackage)
                    }
                } catch (_: Throwable) {
                    // Legacy settings XML may be absent on some builds.
                }
            }
        }
    }
}

private fun rewriteManifestPackage(doc: Document, oldPkg: String, newPkg: String) {
    val manifest = doc.documentElement
    manifest.setAttribute("package", newPkg)

    val allElements = doc.getElementsByTagName("*")
    for (i in 0 until allElements.length) {
        val el = allElements.item(i) as? Element ?: continue
        when (el.tagName) {
            "permission", "uses-permission" -> {
                el.replaceAndroidAttrPrefix("name", "$oldPkg.", "$newPkg.")
            }
            "provider" -> {
                val auth = el.getAndroidAttr("authorities")
                if (!auth.isNullOrBlank()) {
                    val rewritten = auth.split(";").joinToString(";") { part ->
                        when {
                            part == oldPkg -> newPkg
                            part.startsWith("$oldPkg.") -> newPkg + part.removePrefix(oldPkg)
                            else -> part
                        }
                    }
                    if (rewritten != auth) {
                        el.setAndroidAttr("authorities", rewritten)
                    }
                }
                el.replaceAndroidAttrPrefix("permission", "$oldPkg.", "$newPkg.")
                el.replaceAndroidAttrPrefix("readPermission", "$oldPkg.", "$newPkg.")
                el.replaceAndroidAttrPrefix("writePermission", "$oldPkg.", "$newPkg.")
            }
            "receiver", "service", "activity", "activity-alias" -> {
                el.replaceAndroidAttrPrefix("permission", "$oldPkg.", "$newPkg.")
            }
            "meta-data" -> {
                val name = el.getAndroidAttr("name")
                if (name != null && name.endsWith(":$oldPkg")) {
                    el.setAndroidAttr("name", name.removeSuffix(":$oldPkg") + ":$newPkg")
                }
            }
            "data" -> {
                val host = el.getAndroidAttr("host")
                if (host == "deeplink.$oldPkg") {
                    el.setAndroidAttr("host", "deeplink.$newPkg")
                }
            }
        }
    }
}

private fun rewriteSettingsTargetPackage(doc: Document, oldPkg: String, newPkg: String) {
    val intents = doc.getElementsByTagName("intent")
    for (i in 0 until intents.length) {
        val intent = intents.item(i) as? Element ?: continue
        if (intent.getAndroidAttr("targetPackage") == oldPkg) {
            intent.setAndroidAttr("targetPackage", newPkg)
        }
    }
}

private fun Element.directChildElements(tagName: String): Sequence<Element> = sequence {
    val nodes = childNodes
    for (i in 0 until nodes.length) {
        val node = nodes.item(i)
        if (node.nodeType == Node.ELEMENT_NODE && node is Element && node.tagName == tagName) {
            yield(node)
        }
    }
}

private fun Element.getAndroidAttr(localName: String): String? {
    val ns = getAttributeNS(ANDROID_NS, localName)
    if (ns.isNotBlank()) return ns
    return getAttribute("android:$localName").takeIf { it.isNotBlank() }
}

private fun Element.setAndroidAttr(localName: String, value: String) {
    setAttributeNS(ANDROID_NS, "android:$localName", value)
}

private fun Element.replaceAndroidAttrPrefix(localName: String, oldPrefix: String, newPrefix: String) {
    val value = getAndroidAttr(localName) ?: return
    if (value.startsWith(oldPrefix)) {
        setAndroidAttr(localName, newPrefix + value.removePrefix(oldPrefix))
    }
}
