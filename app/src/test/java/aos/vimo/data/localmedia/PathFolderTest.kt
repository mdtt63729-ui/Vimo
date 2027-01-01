package aos.vimo.data.localmedia

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PathFolderTest {
    @Test
    fun `a song's folder is its own path, named by its last part`() {
        assertThat(pathFolder("/storage/emulated/0/Music/Vimo/")).isEqualTo(PathFolder("/storage/emulated/0/Music/Vimo", "Vimo"))
    }

    @Test
    fun `a playlist's folder inside Vimo is its own folder`() {
        val folder = pathFolder("/storage/emulated/0/Download/Vimo/Road Trip/")

        assertThat(folder.name).isEqualTo("Road Trip")
        assertThat(folder.id).isNotEqualTo(pathFolder("/storage/emulated/0/Download/Vimo/").id)
    }

    @Test
    fun `two folders with one name stay apart`() {
        assertThat(pathFolder("/storage/emulated/0/Music/Vimo/").id).isNotEqualTo(pathFolder("/storage/emulated/0/Download/Vimo/").id)
    }

    @Test
    fun `a song with no path has no folder name`() {
        assertThat(pathFolder("")).isEqualTo(PathFolder("", ""))
    }
}
