# DDC - Dynamic Discovery Client

A command-line application for discovering and fetching metadata from SMP (Service Metadata Publisher) servers using DNS-based discovery mechanisms.

## Table of Contents

- [Overview](#overview)
- [Installation](#installation)
- [Usage](#usage)
    - [Commands](#commands)
    - [Options](#options)
- [Examples](#examples)
    - [Get Command Examples](#get-command-examples)
    - [DNS Command Examples](#dns-command-examples)

## Overview

DDC is a command-line tool that provides two main functionalities:
- **get**: Discovers and fetches metadata from SMP servers
- **dns**: Discovers SMP server locations using DNS queries

## Installation

```bash
# Download the latest release
# Run the application
java -jar ddc.jar [command] [options]
```

## Usage

### Commands

| Command | Description |
|---------|-------------|
| `-get` | Command discovers and fetch metadata from SMP |
| `-dns` | Command discovers SMP location |
| `-h`, `--help` | Prints help information |

### Options

#### Resource Identification Options

| Short | Long | Required | Description |
|-------|------|----------|-------------|
| `-ri` | `--resource-identifier` | Yes* | Resource (party) identifier, example: `0088:98765digit` |
| `-rs` | `--resource-scheme` | No | Resource (party) scheme, example: `iso6523-actorid-upis` |
| `-si` | `--subresource-identifier` | No | Subresource identifier, example: `Invoice` |
| `-ss` | `--subresource-scheme` | No | Subresource scheme, example: `org:xml` |

*Required for both `-get` and `-dns` commands

#### DNS Discovery Options

| Short | Long | Description |
|-------|------|-------------|
| `-d` | `--domain` | Network DNS domain, example: `acc.edelivery.tech.ec.europa.eu` |
| `-s` | `--services` | Comma separated NAPTR service values, example: `Meta:SMP,meta:cppa` |
| `-t` | `--dns-type` | List of DNS record types, example: `CNAME,NAPTR` |

#### SMP Connection Options

| Short | Long | Description                                                                                                                                  |
|-------|------|----------------------------------------------------------------------------------------------------------------------------------------------|
| `-smp` | `--smp-url` | If provided, SMP URL is used instead of DNS discovery                                                                                        |
| `-o` | `--output` | Output filename. If file already exists it is overwritten. If not provided, output is printed to a file with name of resource/subresource id |

#### TLS Configuration Options

| Short | Long | Description                                 |
|-------|------|---------------------------------------------|
| `-tf` | `--truststore-filepath` | TLS truststore file path                    |
| `-tp` | `--truststore-password` | TLS truststore password                     |
| `-tt` | `--truststore-type` | TLS truststore type. Default: `PKCS12`      |
| `-kf` | `--keystore-filepath` | Client TLS keystore file path               |
| `-kp` | `--keystore-password` | Client TLS keystore password                |
| `-kt` | `--keystore-type` | Client TLS keystore type. Default: `PKCS12` |
| `-kkp` | `--keystore-key-password` | Client TLS keystore alias password          |
| `-nthv` | `--no-tls-hostname-validation"` | if provided skip  hostname and the CN of the TLS server certificate validation|

#### Authentication Options

| Short | Long | Description |
|-------|------|-------------|
| `-atn` | `--access-token-name` | Access token name |
| `-atv` | `--access-token-value` | Access token value |
| `-jwta` | `--jwt-url` | JWT authorization server URL, used for JWT authentication |
| `-jwtc` | `--jwt-client-id` | JWT client ID, used for JWT authentication |
| `-jwts` | `--jwt-scopes` | JWT scope, used for JWT authentication |

#### Proxy Configuration Options
| Short | Long | Description |
|-------|------|-------------|
| `-ph` | `--proxy-host` | Proxy host for HTTP requests, example: `proxy.example.com` |
| `-ps` | `--proxy-scheme` | Proxy scheme: `http` or `https`. Default: `http` |
| `-pp` | `--proxy-port` | Proxy port, example: `8080`. Default: `8080` |
| `-pnh` | `--proxy-no-proxy-hosts` | Comma separated list of hosts that should bypass the proxy, example: `localhost` |
| `-pxu` | `--proxy-username` | Proxy username (used in combination with proxy-host) |
| `-pxp` | `--proxy-password` | Proxy password (used in combination with proxy-host) |

## Examples

### Get Command Examples

#### Basic metadata retrieval

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis -d acc.edelivery.tech.ec.europa.eu
```

#### Retrieve metadata with subresource

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis -si Invoice -ss org:xml -d acc.edelivery.tech.ec.europa.eu
```

#### Retrieve metadata with proxy configuration

```bash
java -jar ddc.jar -get -ri 1234:test123456789 -rs iso6523-actorid-upis -d test.acc.edelivery.tech.ec.europa.eu -ph 172.19.0.5 -pp 3127 
```

#### Retrieve metadata with authenticated proxy

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis -d acc.edelivery.tech.ec.europa.eu -ph proxy.example.com -pp 8080 -pxu username -pxp password
```

#### Retrieve metadata with TLS configuration

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis -d acc.edelivery.tech.ec.europa.eu -tf /path/to/truststore.p12 -tp truststorePassword -kf /path/to/keystore.p12 -kp keystorePassword
```

#### Retrieve metadata and save to file

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis -d acc.edelivery.tech.ec.europa.eu -o metadata-output.xml
```

#### Retrieve metadata using direct SMP URL (skip DNS discovery)

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis -smp https://smp.example.com
```

#### TLS Configuration

For secure connections, configure the truststore and optionally the keystore for mutual TLS:

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis \
  -d acc.edelivery.tech.ec.europa.eu \
  -tf /path/to/truststore.p12 \
  -tp truststorePassword \
  -tt PKCS12 \
  -kf /path/to/keystore.p12 \
  -kp keystorePassword \
  -kt PKCS12 \
  -kkp keyAliasPassword
```

#### Proxy Configuration

Configure HTTP/HTTPS proxy with optional authentication:

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis \
  -d acc.edelivery.tech.ec.europa.eu \
  -ps https \
  -ph proxy.example.com \
  -pp 8080 \
  -pxu proxyuser \
  -pxp proxypass \
  -pnh localhost,127.0.0.1
```

#### Authentication

Use access tokens for API authentication:

```bash
java -jar ddc.jar -get -ri 0088:98765digit -rs iso6523-actorid-upis \
  -d acc.edelivery.tech.ec.europa.eu \
  -atn my-token \
  -atv my-token-value
```

### DNS Command Examples

#### Basic DNS discovery

```bash
java -jar ddc.jar -dns -ri 0088:98765digit -rs iso6523-actorid-upis -d acc.edelivery.tech.ec.europa.eu
```

#### DNS discovery with specific record types

```bash
java -jar ddc.jar -dns -ri 0088:98765digit -rs iso6523-actorid-upis -d acc.edelivery.tech.ec.europa.eu -t CNAME,NAPTR
```

#### DNS discovery with NAPTR service filtering

```bash
java -jar ddc.jar -dns -ri 0088:98765digit -rs iso6523-actorid-upis -d acc.edelivery.tech.ec.europa.eu -s Meta:SMP,meta:cppa
```

#### DNS discovery with all options

```bash
java -jar ddc.jar -dns -ri 1234:test123456789 -rs iso6523-actorid-upis -d test.acc.edelivery.tech.ec.europa.eu -t CNAME,NAPTR -s Meta:SMP
```


## Help

To display help information:

```bash
java -jar ddc.jar -h
```

For command-specific help:

```bash
java -jar ddc.jar -get -h
java -jar ddc.jar -dns -h
```
