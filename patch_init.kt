                try {
                    if (t.isNotEmpty() || p != null) {
                        val profile = p ?: GamificationProfile()
                        backupManager.saveBackup(t, profile)
                        val email = googleUserEmail.value
                        if (isGoogleLoggedIn.value && email != null) {
                            val jsonStr = backupManager.getBackupJsonString(t, profile)
                            cloudSyncManager.syncToCloud(email, jsonStr)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("TaskViewModel", "Error autosaving backup", e)
                }
