package ranarth.kagiri

import org.junit.rules.TestWatcher
import org.junit.runner.Description

class CiFailureAnnotationRule : TestWatcher() {
    override fun failed(e: Throwable, description: Description) {
        val message = (e.message ?: e.javaClass.name)
            .replace("%", "%25")
            .replace("\r", "%0D")
            .replace("\n", "%0A")
        println("::error title=${description.className}.${description.methodName}::$message")
    }
}
