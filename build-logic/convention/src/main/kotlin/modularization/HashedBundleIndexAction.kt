package modularization

import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Task
import org.gradle.api.tasks.Sync

internal class HashedBundleIndexAction : Action<Task> {

    override fun execute(task: Task) {
        val distribution = (task as Sync).destinationDir
        val files = distribution.list().orEmpty().sorted()
        val bundle = files.filter(BUNDLE_NAME::matches).singleOrNull()
            ?: throw GradleException("Expected exactly one webApp.<hash>.js in $distribution, found: $files")
        val index = distribution.resolve("index.html")
        val html = index.readText()
        if (html.split(SCRIPT_TAG).size != 2) {
            throw GradleException("Expected exactly one $SCRIPT_TAG in $index")
        }
        index.writeText(html.replace(SCRIPT_TAG, SCRIPT_TAG.replace(DEVELOPMENT_BUNDLE, bundle)))
    }

    private companion object {
        const val DEVELOPMENT_BUNDLE = "webApp.js"
        const val SCRIPT_TAG = """<script defer src="$DEVELOPMENT_BUNDLE"></script>"""
        val BUNDLE_NAME = Regex("""webApp\.[0-9a-f]+\.js""")
    }
}
