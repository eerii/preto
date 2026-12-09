# preto dev shell. nixpkgs comes from the system pin in /etc/nixos.
let
  sources = import /etc/nixos/npins;
  pkgs = import sources.nixpkgs { };
in
pkgs.mkShell {
  packages = with pkgs; [
    jdk21
    gradle
    postgresql
    git
    curl
    jq
  ];

  JAVA_HOME = "${pkgs.jdk21}";

  shellHook = ''
    export GRADLE_USER_HOME="$PWD/.gradle-home"
    export PGDATA="$PWD/.pgdata"
    export PGHOST="$PWD/.pgdata"
    export PGPORT=5433
    export PGUSER=preto
    export PGDATABASE=preto

    if [ ! -d "$PGDATA" ]; then
      echo "Postgres sen inicializar. Executa: bin/pg init"
    fi
  '';
}
