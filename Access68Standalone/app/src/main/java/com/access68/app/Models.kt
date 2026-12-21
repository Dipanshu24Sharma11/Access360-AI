package com.access68.app

data class ChatMessage(val id: String = System.currentTimeMillis().toString(), val text: String, val isUser: Boolean, val modelUsed: String = "")
data class TeamMember(val id: String, val name: String, val role: String, val skills: String)
data class TaskItem(val id: String, val title: String, val assignedTo: String, val status: String = "Pending", val aiReason: String = "")
