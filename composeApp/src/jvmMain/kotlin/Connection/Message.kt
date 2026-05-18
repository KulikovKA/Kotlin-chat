package Connection


class Message {

    constructor(message: String,
                orig: User = User("admin"),
                dest: User? = null) {
        this.message = message
        this.orig = orig
        this.dest = dest
    }

    override fun toString(): String {
        return if (dest != null) {
            "${orig.username} → ${dest.username}: $message"
        } else {
            "${orig.username}: $message"
        }
    }

    val message: String

    val orig: User

    val dest: User?
}