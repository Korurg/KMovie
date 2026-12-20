package com.github.korurg.unit.feature.docker

import com.github.korurg.feature.docker.client.DockerInspectParser
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.shared.serialization.AppJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `docker inspect` is decoded into the snapshot the container checks rely on. */
class DockerInspectParserTest {

    private val parser = DockerInspectParser(AppJson.network)

    private val inspectOutput = """
        [
          {
            "Id": "sha256:abc123",
            "Created": "2026-01-02T03:04:05.000000000Z",
            "Path": "/init",
            "Args": [],
            "State": {
              "Status": "running",
              "Running": true,
              "Paused": false,
              "Restarting": false,
              "OOMKilled": false,
              "Dead": false,
              "Pid": 1234,
              "ExitCode": 0,
              "Error": "",
              "StartedAt": "2026-01-02T03:04:06.000000000Z",
              "FinishedAt": "0001-01-01T00:00:00Z"
            },
            "Image": "sha256:def456",
            "Name": "/kmovie-jackett-local",
            "RestartCount": 0,
            "Driver": "overlay2",
            "HostConfig": {
              "Binds": ["/home/user/.kmovie/jackett/config:/config"],
              "NetworkMode": "kmovie-jackett",
              "PortBindings": {
                "9117/tcp": [
                  {
                    "HostIp": "127.0.0.1",
                    "HostPort": "9117"
                  }
                ],
                "8191/tcp": [
                  {
                    "HostIp": "",
                    "HostPort": "8191"
                  }
                ]
              },
              "RestartPolicy": {"Name": "no", "MaximumRetryCount": 0}
            },
            "Mounts": [
              {
                "Type": "bind",
                "Source": "/home/user/.kmovie/jackett/config",
                "Destination": "/config",
                "Mode": "",
                "RW": true,
                "Propagation": "rprivate"
              },
              {
                "Type": "volume",
                "Name": "cache",
                "Source": "/var/lib/docker/volumes/cache/_data",
                "Destination": "/cache",
                "Driver": "local",
                "Mode": "z",
                "RW": true,
                "Propagation": ""
              }
            ],
            "Config": {
              "Hostname": "kmovie-jackett-local",
              "Domainname": "",
              "User": "",
              "AttachStdin": false,
              "ExposedPorts": {"9117/tcp": {}},
              "Env": [
                "PUID=1000",
                "PGID=1000",
                "TZ=Europe/Moscow",
                "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin",
                "INVALID"
              ],
              "Cmd": ["/init"],
              "Image": "lscr.io/linuxserver/jackett:latest",
              "Volumes": null,
              "WorkingDir": "",
              "Entrypoint": ["/init"],
              "Labels": {
                "kmovie.managed": "jackett",
                "kmovie.connection": "local",
                "org.opencontainers.image.title": "Jackett"
              }
            },
            "NetworkSettings": {
              "Bridge": "",
              "SandboxID": "sandbox",
              "HairpinMode": false,
              "Ports": {
                "9117/tcp": [{"HostIp": "127.0.0.1", "HostPort": "9117"}]
              },
              "Networks": {
                "kmovie-jackett": {
                  "IPAMConfig": null,
                  "Links": null,
                  "Aliases": ["kmovie-jackett-local"],
                  "MacAddress": "02:42:ac:14:00:02",
                  "DriverOpts": null,
                  "NetworkID": "net-id-1",
                  "EndpointID": "endpoint-id-1",
                  "Gateway": "172.20.0.1",
                  "IPAddress": "172.20.0.2",
                  "IPPrefixLen": 16
                },
                "bridge": {
                  "NetworkID": "net-id-2",
                  "Gateway": "172.17.0.1",
                  "IPAddress": "172.17.0.3"
                }
              }
            }
          }
        ]
    """.trimIndent()

    @Test
    fun `docker inspect output is read into a container snapshot`() {
        val snapshot = assertNotNull(parser.parse(inspectOutput, "kmovie-jackett-local"))

        assertEquals("sha256:abc123", snapshot.id)
        assertEquals("lscr.io/linuxserver/jackett:latest", snapshot.image)
        assertTrue(snapshot.running)
        assertEquals("running", snapshot.status)
        assertEquals(
            listOf(
                MountPoint("/home/user/.kmovie/jackett/config", "/config"),
                MountPoint("/var/lib/docker/volumes/cache/_data", "/cache"),
            ),
            snapshot.mountPoints,
        )
        assertEquals(
            listOf(
                PortBinding(hostIp = "127.0.0.1", hostPort = 9117, containerPort = 9117),
                PortBinding(hostIp = "", hostPort = 8191, containerPort = 8191),
            ),
            snapshot.portBindings,
        )
        assertEquals(
            mapOf(
                "kmovie.managed" to "jackett",
                "kmovie.connection" to "local",
                "org.opencontainers.image.title" to "Jackett",
            ),
            snapshot.labels,
        )
        assertEquals(listOf("kmovie-jackett", "bridge"), snapshot.networks)
        assertEquals(
            mapOf(
                "PUID" to "1000",
                "PGID" to "1000",
                "TZ" to "Europe/Moscow",
                "PATH" to "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin",
            ),
            snapshot.environment,
        )
    }

    @Test
    fun `missing sections fall back to neutral values`() {
        val snapshot = parser.parse("""[{"Id":"abc"}]""", "abc")

        assertEquals(
            ContainerSnapshot(
                id = "abc",
                image = "",
                running = false,
                status = "",
                mountPoints = emptyList(),
                portBindings = emptyList(),
                labels = emptyMap(),
            ),
            snapshot,
        )
    }

    @Test
    fun `incomplete mounts and port bindings are skipped`() {
        val output = """
            [
              {
                "Id": "abc",
                "HostConfig": {
                  "PortBindings": {
                    "8080/tcp": [{"HostIp": "127.0.0.1"}],
                    "not-a-port/tcp": [{"HostPort": "8080"}]
                  }
                },
                "Mounts": [{"Source": "/host"}]
              }
            ]
        """.trimIndent()

        val snapshot = assertNotNull(parser.parse(output, "abc"))

        assertEquals(false, snapshot.running)
        assertEquals(emptyList(), snapshot.mountPoints)
        assertEquals(emptyList(), snapshot.portBindings)
    }

    @Test
    fun `malformed or unexpected inspect output is rejected`() {
        assertNull(parser.parse("{not json", "bad"))
        assertNull(parser.parse("{}", "object"))
        assertNull(parser.parse("[]", "empty"))
    }
}
