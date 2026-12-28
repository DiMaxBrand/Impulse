# Reaction picker data

The app's emoji_category CSV resources override the matching resources from
AndroidX Emoji Picker 1.6.0 (Apache 2.0). They preserve its categories and
variant groups, with missing fully qualified Emoji 16.0 and 17.0 sequences
taken from the [Unicode Emoji 17.0 test data](https://unicode.org/Public/17.0.0/emoji/emoji-test.txt).
Emoji rendering and filtering still use AndroidX and the device's available fonts.
When AndroidX updates its catalog, compare these overrides against it and remove
any overrides the library has superseded.
