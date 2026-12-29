# Shared by the commands of the test site: it speaks to Dokploy, which holds the settings of each service.
# Installed as /usr/local/lib/marocsphere.sh. The key of Dokploy stays in /root/.dokploy-cle and is never shown.
set -u; umask 077
CLE=/root/.dokploy-cle; SERVICES=/root/.dokploy-services; LOG=/root/mise-a-jour.log; HOTE=https://api.preview.marocsphere.com
declare -A CONTENEUR=([api]=api [fatima]=ai-engine [site]=landing [partenaire]=partner-dash [admin]=admin-dash)
# cle <name>: reads a key typed or pasted here into $C, never shown. Drops what some terminals add around a paste.
cle(){ local i; for i in 1 2 3; do [ -t 0 ] && echo "Colle ta cle $1 (clic droit dans la fenetre), puis appuie sur Entree. Rien ne s'affiche, c'est normal."
  IFS= read -rs C || true; echo; C=$(printf %s "$C" | sed -E 's/(\x1b|\^\[)?\[20[01]~//g' | tr -cd 'A-Za-z0-9._-'); [ -n "$C" ] && { echo "Recu : ${#C} caracteres."; return 0; }
  [ -t 0 ] || break; echo "Je n'ai rien recu. On recommence."; done; non "Aucune cle recue. Rien n'a change."; }
non(){ echo "$1"; exit 1; }
# dk project.all | dk compose.update < body.json
dk(){ if [ -t 0 ] || [ "${2:-}" = lire ]; then curl -sf -m 30 -K <(printf 'header = "x-api-key: %s"\n' "$(cat $CLE)") "http://127.0.0.1:3000/api/$1" </dev/null
  else curl -sf -m 60 -K <(printf 'header = "x-api-key: %s"\n' "$(cat $CLE)") -H 'Content-Type: application/json' --data-binary @- "http://127.0.0.1:3000/api/$1"; fi; }
id(){ awk -v n="$1" '$1==n{print $2}' $SERVICES; }
app(){ awk -v n="$1" '$1==n{print $3}' $SERVICES; }
service(){ dk "compose.one?composeId=$(id "$1")" lire; }
reglages(){ service "$1" | jq -r '.env // ""'; }
ecrire(){ local e; e=$(cat); [ -n "$e" ] || return 1; E="$e" jq -n --arg i "$(id "$1")" '{composeId:$i,env:env.E,createEnvFile:true}' | dk compose.saveEnvironment >/dev/null; }
lire(){ reglages "$1" | sed -n "s/^$2=//p" | tail -1; }
regler(){ reglages "$1" | K="$2" V="$3" awk 'BEGIN{k=ENVIRON["K"];v=ENVIRON["V"]} index($0,k"=")==1{print k"="v;d=1;next}{print} END{if(!d)print k"="v}' | ecrire "$1"; }
conteneur(){ docker ps -aq --filter "label=com.docker.compose.project=$(app "$1")" --filter "label=com.docker.compose.service=${CONTENEUR[$1]}" --filter label=com.docker.compose.oneoff=False | head -1; }
sain(){ for _ in $(seq 1 30); do [ "$(docker inspect -f '{{.State.Health.Status}}' "$(conteneur "$1")" 2>/dev/null)" = healthy ] && return 0; sleep 3; done; return 1; }
# Asks Dokploy to deploy a service, waits for its answer, then for the service to be healthy.
deployer(){ local t="$2 ($(date +%H:%M:%S))" s=""; jq -n --arg i "$(id "$1")" --arg t "$t" '{composeId:$i,title:$t}' | dk compose.deploy >/dev/null || return 1
  for _ in $(seq 1 60); do sleep 3; s=$(service "$1" | jq -r --arg t "$t" '[.deployments[]|select(.title==$t)][0].status // ""'); case "$s" in done) sain "$1"; return;; error|cancelled) return 1;; esac; done; return 1; }
version(){ [[ "${1:-}" =~ ^v[0-9]+\.[0-9]+\.[0-9]+-preview$ ]] || non "Exemple : $(basename "$0") v0.1.15-preview"; }
publiee(){ docker manifest inspect "ghcr.io/kalynux/marocsphere-$1:$2" >/dev/null 2>&1 || non "GitHub n'a pas encore fabrique $1 $2. Reessaie dans quelques minutes. Rien n'a change."; }
# outil <version> <arguments of the API's jar>: one command of the API, beside the running one.
outil(){ local v=$1; shift; (cd "/etc/dokploy/compose/$(app api)/code" && API_TAG=$v docker compose -p "$(app api)" run --rm --no-deps -T "${OPT[@]}" api "$@" </dev/null); }
OPT=()
# question <text>: asks Fatima as the simulated client; prints the HTTP code, the answer goes to $T.
question(){ local J; J=$(mktemp); T=$(mktemp); jq -n --arg p "$(cat /root/marocsphere-seed-password)" '{email:"client1@marocsphere.test",password:$p}' | curl -s -m 20 -c "$J" -o /dev/null -H 'Content-Type: application/json' -H 'Origin: https://preview.marocsphere.com' --data-binary @- $HOTE/api/auth/login
  CODE=$(jq -n --arg m "$1" '{message:$m}' | curl -s -m 70 -b "$J" -o "$T" -w '%{http_code}' -H 'Content-Type: application/json' -H 'Origin: https://preview.marocsphere.com' --data-binary @- $HOTE/api/client/assistant/chat); rm -f "$J"; [ "$CODE" = 200 ]; }
reponse(){ jq -r '[.. | .body? // empty] | last' "$T" | head -c 700; echo; rm -f "$T"; }
[ "$(basename "$0")" = brancher-dokploy ] || { [ -s $CLE ] && [ -s $SERVICES ]; } || non "Dokploy n'est pas encore branche. Lance d'abord : brancher-dokploy"
