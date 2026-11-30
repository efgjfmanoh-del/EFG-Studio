package com.efg.studio
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.*

/** Foreground lease for the existing multitrack worker, only for playback without mic. */
class BackgroundPlaybackService:Service(){
 private data class Lease(val token:String,val title:String,val session:LiveSession,var started:Boolean=false)
 companion object{
  private const val CHANNEL="studio_playback"
  private const val ID=7102
  private const val STOP="com.efg.studio.PLAYBACK_STOP"
  private const val TOKEN="playback_token"
  private var lease:Lease?=null // main looper only
  fun owns(token:String)=lease?.token==token
  fun begin(context:Context,token:String,title:String,session:LiveSession):Boolean{
   if(lease!=null)return false
   lease=Lease(token,title,session)
   return try{context.startForegroundService(Intent(context,BackgroundPlaybackService::class.java).putExtra(TOKEN,token));true}catch(e:Exception){lease=null;false}
  }
  fun end(context:Context,token:String){
   val current=lease?.takeIf{it.token==token}?:return
   lease=null
   current.session.stop()
   if(!current.started){current.started=true;current.session.start()}
   context.stopService(Intent(context,BackgroundPlaybackService::class.java))
  }
 }
 private var activeToken:String?=null
 private var wake:PowerManager.WakeLock?=null
 private var media:MediaSession?=null
 private var focus:AudioFocusRequest?=null
 private var registered=false
 private val handler=Handler(Looper.getMainLooper())
 private val manager get()=getSystemService(AudioManager::class.java)
 private val noisy=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){if(intent.action==AudioManager.ACTION_AUDIO_BECOMING_NOISY)stopPlayback()}}
 private val ticker=object:Runnable{override fun run(){val current=lease?.takeIf{it.token==activeToken}?:return;media?.setPlaybackState(state(current.session.positionMs));handler.postDelayed(this,1000)}}
 private fun state(ms:Int)=PlaybackState.Builder().setActions(PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP).setState(PlaybackState.STATE_PLAYING,ms.toLong(),1f).build()
 override fun onBind(intent:Intent?):IBinder?=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  val token=intent?.getStringExtra(TOKEN)
  if(intent?.action==STOP){if(token!=null&&token==activeToken)stopPlayback();return START_NOT_STICKY}
  val current=lease?.takeIf{it.token==token}
  if(current==null){stopSelf(startId);return START_NOT_STICKY}
  if(activeToken==token)return START_NOT_STICKY
  releaseResources();activeToken=token
  try{
   getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL,"Reprodução do EFG Studio",NotificationManager.IMPORTANCE_LOW))
   val open=PendingIntent.getActivity(this,ID,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val stop=PendingIntent.getService(this,ID+1,Intent(this,BackgroundPlaybackService::class.java).setAction(STOP).putExtra(TOKEN,token),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   media=MediaSession(this,"EFG Studio").apply{
    setCallback(object:MediaSession.Callback(){override fun onPause(){stopPlayback()};override fun onStop(){stopPlayback()}},handler)
    setSessionActivity(open)
    setMetadata(android.media.MediaMetadata.Builder().putString(android.media.MediaMetadata.METADATA_KEY_TITLE,current.title).putString(android.media.MediaMetadata.METADATA_KEY_ARTIST,"EFG Studio").build())
    setPlaybackState(state(current.session.positionMs));isActive=true
   }
   val notification=Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("EFG Studio · reprodução").setContentText(current.title).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC).addAction(Notification.Action.Builder(android.R.drawable.ic_media_pause,"Pausar",stop).build()).setStyle(Notification.MediaStyle().setMediaSession(media!!.sessionToken).setShowActionsInCompactView(0)).build()
   if(Build.VERSION.SDK_INT>=29)startForeground(ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)else startForeground(ID,notification)
   wake=getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"EFGStudio:playlist").apply{setReferenceCounted(false);acquire(11*60*1000L)}
   val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setWillPauseWhenDucked(true).setOnAudioFocusChangeListener({change->if(change==AudioManager.AUDIOFOCUS_LOSS||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT||change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)stopPlayback()},handler).build()
   focus=request;check(manager.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
   val filter=IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
   if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,filter,Context.RECEIVER_NOT_EXPORTED)else registerReceiver(noisy,filter)
   registered=true;current.started=true;current.session.start();handler.post(ticker)
  }catch(e:Exception){current.session.stop();if(!current.started){current.started=true;current.session.start()};stopSelf(startId)}
  return START_NOT_STICKY
 }
 private fun stopPlayback(){lease?.takeIf{it.token==activeToken}?.session?.stop()}
 private fun releaseResources(){
  handler.removeCallbacksAndMessages(null)
  if(registered){runCatching{unregisterReceiver(noisy)};registered=false}
  focus?.let{manager.abandonAudioFocusRequest(it)};focus=null
  media?.release();media=null
  wake?.let{if(it.isHeld)it.release()};wake=null
 }
 override fun onDestroy(){
  val current=lease?.takeIf{it.token==activeToken}
  if(current!=null){current.session.stop();if(!current.started){current.started=true;current.session.start()}}
  releaseResources();stopForeground(STOP_FOREGROUND_REMOVE);activeToken=null;super.onDestroy()
 }
}
