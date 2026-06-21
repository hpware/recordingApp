package com.recorder.core.bluetooth

import com.recorder.core.model.LensType
import com.recorder.core.model.RemoteCommand

interface CommandCallback {
    fun onStartRecord()
    fun onStopRecord()
    fun onPauseRecord()
    fun onResumeRecord()
    fun onMarkEvent(label: String)
    fun onSwitchCamera(lensType: String)
    fun onSetResolution(resolution: String)
    fun onStatusRequest()
}

class CommandProcessor(private val callback: CommandCallback) {

    companion object {
        private val VALID_LENS_TYPES = LensType.entries.map { it.name }.toSet()
        private val VALID_RESOLUTIONS = setOf("1080p30", "1080p60", "4K30", "4K60")
        private val MARK_EVENT_REGEX = Regex("^[a-zA-Z0-9 -]{1,100}$")
        private const val MAX_PARAM_LENGTH = 200
    }

    fun processCommand(raw: String): String {
        val message = BluetoothProtocol.decode(raw)

        if (message !is BluetoothMessage.Command) {
            return BluetoothProtocol.encodeResponse(
                RemoteCommand.STATUS,
                ResponseStatus.ERROR,
                "Invalid command"
            )
        }

        return try {
            val response = executeCommand(message)
            response
        } catch (e: Exception) {
            BluetoothProtocol.encodeResponse(
                message.remoteCommand,
                ResponseStatus.ERROR,
                e.message
            )
        }
    }

    private fun validateParamLength(params: List<String>): Boolean {
        return params.all { it.length <= MAX_PARAM_LENGTH }
    }

    private fun executeCommand(command: BluetoothMessage.Command): String {
        if (!validateParamLength(command.params)) {
            return BluetoothProtocol.encodeResponse(
                command.remoteCommand,
                ResponseStatus.ERROR,
                "Parameter too long"
            )
        }

        return when (command.remoteCommand) {
            RemoteCommand.START_RECORD -> {
                callback.onStartRecord()
                ack(RemoteCommand.START_RECORD)
            }

            RemoteCommand.STOP_RECORD -> {
                callback.onStopRecord()
                ack(RemoteCommand.STOP_RECORD)
            }

            RemoteCommand.PAUSE_RECORD -> {
                callback.onPauseRecord()
                ack(RemoteCommand.PAUSE_RECORD)
            }

            RemoteCommand.RESUME_RECORD -> {
                callback.onResumeRecord()
                ack(RemoteCommand.RESUME_RECORD)
            }

            RemoteCommand.MARK_EVENT -> {
                val label = command.params.firstOrNull() ?: "event"
                if (!MARK_EVENT_REGEX.matches(label)) {
                    return BluetoothProtocol.encodeResponse(
                        RemoteCommand.MARK_EVENT,
                        ResponseStatus.ERROR,
                        "Invalid label: must be alphanumeric/spaces/hyphens, max 100 chars"
                    )
                }
                callback.onMarkEvent(label)
                ack(RemoteCommand.MARK_EVENT, label)
            }

            RemoteCommand.SWITCH_CAMERA -> {
                val lensType = command.params.firstOrNull() ?: "WIDE"
                if (lensType !in VALID_LENS_TYPES) {
                    return BluetoothProtocol.encodeResponse(
                        RemoteCommand.SWITCH_CAMERA,
                        ResponseStatus.ERROR,
                        "Invalid lens type: $lensType"
                    )
                }
                callback.onSwitchCamera(lensType)
                ack(RemoteCommand.SWITCH_CAMERA, lensType)
            }

            RemoteCommand.SET_RESOLUTION -> {
                val resolution = command.params.firstOrNull() ?: "1080p30"
                if (resolution !in VALID_RESOLUTIONS) {
                    return BluetoothProtocol.encodeResponse(
                        RemoteCommand.SET_RESOLUTION,
                        ResponseStatus.ERROR,
                        "Invalid resolution: $resolution"
                    )
                }
                callback.onSetResolution(resolution)
                ack(RemoteCommand.SET_RESOLUTION, resolution)
            }

            RemoteCommand.STATUS -> {
                callback.onStatusRequest()
                ack(RemoteCommand.STATUS)
            }

            RemoteCommand.PING -> {
                BluetoothProtocol.encodeResponse(RemoteCommand.PING, ResponseStatus.OK)
            }

            RemoteCommand.PONG -> {
                BluetoothProtocol.encodeResponse(RemoteCommand.PONG, ResponseStatus.OK)
            }
        }
    }

    private fun ack(command: RemoteCommand, data: String? = null): String {
        return BluetoothProtocol.encodeResponse(command, ResponseStatus.OK, data)
    }
}
