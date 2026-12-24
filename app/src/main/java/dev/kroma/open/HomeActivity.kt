package dev.kroma.open

/**
 * The app's screen as the system starts it. The launcher does not name it but one of the aliases in the manifest, one per icon
 * ([AppIcon]): the first of them keeps the name MainActivity, which home screens made before the icons could be changed point to.
 * The app's own intents name this class, which is always on.
 */
class HomeActivity : MainActivity()
